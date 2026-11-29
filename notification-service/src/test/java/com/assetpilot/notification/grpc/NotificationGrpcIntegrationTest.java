package com.assetpilot.notification.grpc;

import com.assetpilot.notification.proto.v1.CountUnreadRequest;
import com.assetpilot.notification.proto.v1.ListNotificationsRequest;
import com.assetpilot.notification.proto.v1.ListNotificationsResponse;
import com.assetpilot.notification.proto.v1.MarkAllAsReadRequest;
import com.assetpilot.notification.proto.v1.MarkAsReadRequest;
import com.assetpilot.notification.proto.v1.Notification;
import com.assetpilot.notification.proto.v1.NotificationCategory;
import com.assetpilot.notification.proto.v1.NotificationServiceGrpc;
import com.assetpilot.notification.proto.v1.StreamNotificationsRequest;
import com.assetpilot.notification.service.NotificationService;
import com.assetpilot.notification.service.NotificationStreamPublisher;
import com.assetpilot.notification.service.Recipients;
import io.grpc.Context;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static com.assetpilot.notification.TestEvents.assigned;
import static com.assetpilot.notification.TestEvents.interventionCompleted;
import static com.assetpilot.notification.TestEvents.newAssetId;
import static com.assetpilot.notification.TestEvents.newEmployeeId;
import static com.assetpilot.notification.TestEvents.requestCreated;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/** Test d'intégration gRPC : contexte Spring complet + serveur gRPC en mémoire. */
@SpringBootTest(properties = {
        "grpc.server.port=-1",
        "grpc.server.in-process-name=notification-grpc-test",
        "server.port=0"
})
class NotificationGrpcIntegrationTest {

    @Autowired
    NotificationService service;

    @Autowired
    NotificationStreamPublisher publisher;

    private ManagedChannel channel;
    private NotificationServiceGrpc.NotificationServiceBlockingStub blocking;
    private NotificationServiceGrpc.NotificationServiceStub async;

    @BeforeEach
    void setUp() {
        channel = InProcessChannelBuilder.forName("notification-grpc-test").build();
        blocking = NotificationServiceGrpc.newBlockingStub(channel).withDeadlineAfter(2, TimeUnit.SECONDS);
        async = NotificationServiceGrpc.newStub(channel);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
    }

    @Test
    void listCountAndMarkAsReadOverGrpc() {
        String asset = newAssetId();
        long employee = newEmployeeId();
        String recipient = Recipients.employee(employee);
        service.handle(assigned(asset, employee));
        service.handle(interventionCompleted(asset, "INT-10"));

        ListNotificationsResponse list = blocking.listNotifications(ListNotificationsRequest.newBuilder()
                .setRecipient(recipient).build());
        assertThat(list.getNotificationsList()).hasSize(2);
        assertThat(list.getUnreadCount()).isEqualTo(2);
        assertThat(list.getNotificationsList()).allSatisfy(n -> {
            assertThat(n.getRecipient()).isEqualTo(recipient);
            assertThat(n.getAssetId()).isEqualTo(asset);
            assertThat(n.getRead()).isFalse();
            assertThat(n.hasReadAt()).isFalse();
            assertThat(n.getCreatedAt().getSeconds()).isPositive();
        });
        assertThat(list.getNotificationsList()).extracting(Notification::getCategory).containsExactlyInAnyOrder(
                NotificationCategory.NOTIFICATION_CATEGORY_ASSIGNMENT,
                NotificationCategory.NOTIFICATION_CATEGORY_MAINTENANCE);

        Notification read = blocking.markAsRead(MarkAsReadRequest.newBuilder()
                .setNotificationId(list.getNotifications(0).getId()).build()).getNotification();
        assertThat(read.getRead()).isTrue();
        assertThat(read.hasReadAt()).isTrue();

        assertThat(blocking.countUnread(CountUnreadRequest.newBuilder().setRecipient(recipient).build())
                .getUnreadCount()).isEqualTo(1);
        assertThat(blocking.markAllAsRead(MarkAllAsReadRequest.newBuilder().setRecipient(recipient).build())
                .getUpdatedCount()).isEqualTo(1);
        assertThat(blocking.listNotifications(ListNotificationsRequest.newBuilder()
                .setRecipient(recipient).setUnreadOnly(true).build()).getNotificationsList()).isEmpty();
    }

    @Test
    void errorsAreStandardGrpcStatuses() {
        assertThatThrownBy(() -> blocking.listNotifications(ListNotificationsRequest.newBuilder().build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
        assertThatThrownBy(() -> blocking.markAsRead(MarkAsReadRequest.newBuilder()
                .setNotificationId("inconnue").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND));

        List<Throwable> errors = new CopyOnWriteArrayList<>();
        async.streamNotifications(StreamNotificationsRequest.newBuilder().setRecipient("tout-le-monde").build(),
                new CollectingObserver(new CopyOnWriteArrayList<>(), errors));
        await().atMost(2, TimeUnit.SECONDS).until(() -> !errors.isEmpty());
        assertThat(Status.fromThrowable(errors.get(0)).getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void streamDeliversOnlyNewNotificationsOfItsRecipientAndStopsOnCancel() {
        String asset = newAssetId();
        long employee = newEmployeeId();
        String recipient = Recipients.employee(employee);
        List<Notification> received = new CopyOnWriteArrayList<>();
        List<Throwable> errors = new CopyOnWriteArrayList<>();

        Context.CancellableContext context = Context.current().withCancellation();
        context.run(() -> async.streamNotifications(StreamNotificationsRequest.newBuilder()
                .setRecipient(recipient).build(), new CollectingObserver(received, errors)));
        await().atMost(2, TimeUnit.SECONDS).until(() -> publisher.subscriberCount(recipient) == 1);

        service.handle(requestCreated(newAssetId()));          // pour le service IT seulement
        service.handle(assigned(asset, employee));             // pour l'employé
        service.handle(interventionCompleted(asset, "INT-11")); // service IT + employé

        await().atMost(2, TimeUnit.SECONDS).until(() -> received.size() == 2);
        assertThat(received).allSatisfy(n -> assertThat(n.getRecipient()).isEqualTo(recipient));
        assertThat(received).extracting(Notification::getEventType)
                .containsExactly("asset.equipment.assigned", "maintenance.intervention.completed");

        context.cancel(null);
        await().atMost(2, TimeUnit.SECONDS).until(() -> publisher.subscriberCount(recipient) == 0);
        // Seule erreur attendue côté client : l'annulation qu'il a lui-même demandée
        assertThat(errors).allSatisfy(e ->
                assertThat(Status.fromThrowable(e).getCode()).isEqualTo(Status.Code.CANCELLED));
    }

    private record CollectingObserver(List<Notification> received, List<Throwable> errors)
            implements StreamObserver<Notification> {

        @Override
        public void onNext(Notification value) {
            received.add(value);
        }

        @Override
        public void onError(Throwable t) {
            errors.add(t);
        }

        @Override
        public void onCompleted() {
            // Le flux ne se termine que sur annulation
        }
    }
}
