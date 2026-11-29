package com.assetpilot.notification.grpc;

import com.assetpilot.notification.proto.v1.InterventionMessage;
import com.assetpilot.notification.proto.v1.ListMessagesRequest;
import com.assetpilot.notification.proto.v1.ListMessagesResponse;
import com.assetpilot.notification.proto.v1.SendMessageRequest;
import com.assetpilot.notification.service.MessagingService;

import com.assetpilot.notification.model.NotificationEntity;
import com.assetpilot.notification.proto.v1.CountUnreadRequest;
import com.assetpilot.notification.proto.v1.CountUnreadResponse;
import com.assetpilot.notification.proto.v1.ListNotificationsRequest;
import com.assetpilot.notification.proto.v1.ListNotificationsResponse;
import com.assetpilot.notification.proto.v1.MarkAllAsReadRequest;
import com.assetpilot.notification.proto.v1.MarkAllAsReadResponse;
import com.assetpilot.notification.proto.v1.MarkAsReadRequest;
import com.assetpilot.notification.proto.v1.MarkAsReadResponse;
import com.assetpilot.notification.proto.v1.Notification;
import com.assetpilot.notification.proto.v1.NotificationServiceGrpc;
import com.assetpilot.notification.proto.v1.StreamNotificationsRequest;
import com.assetpilot.notification.service.NotificationService;
import com.assetpilot.notification.service.NotificationStreamPublisher;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Implémentation du service gRPC {@code assetpilot.notification.v1.NotificationService}.
 * Les exceptions métier sont converties en statuts gRPC par {@link GrpcExceptionAdvice}.
 */
@GrpcService
public class NotificationGrpcService extends NotificationServiceGrpc.NotificationServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(NotificationGrpcService.class);

    private final NotificationService service;
    private final NotificationStreamPublisher publisher;
    private final MessagingService messaging;

    public NotificationGrpcService(NotificationService service, NotificationStreamPublisher publisher,
                                   MessagingService messaging) {
        this.service = service;
        this.publisher = publisher;
        this.messaging = messaging;
    }

    @Override
    public void sendMessage(SendMessageRequest request, StreamObserver<InterventionMessage> responseObserver) {
        var message = messaging.send(request.getInterventionId(), request.getAssetId(), request.getAuthor(),
                request.getAuthorName(), request.getBody(), request.getNotify());
        responseObserver.onNext(ProtoMapper.toProto(message));
        responseObserver.onCompleted();
    }

    @Override
    public void listMessages(ListMessagesRequest request, StreamObserver<ListMessagesResponse> responseObserver) {
        responseObserver.onNext(ListMessagesResponse.newBuilder()
                .addAllMessages(messaging.list(request.getInterventionId(), request.getLimit()).stream()
                        .map(ProtoMapper::toProto).toList())
                .build());
        responseObserver.onCompleted();
    }

    @Override
    public void listNotifications(ListNotificationsRequest request,
                                  StreamObserver<ListNotificationsResponse> responseObserver) {
        var found = service.list(request.getRecipient(), request.getUnreadOnly(), request.getLimit());
        responseObserver.onNext(ListNotificationsResponse.newBuilder()
                .addAllNotifications(found.stream().map(ProtoMapper::toProto).toList())
                .setUnreadCount(service.countUnread(request.getRecipient()))
                .build());
        responseObserver.onCompleted();
    }

    @Override
    public void countUnread(CountUnreadRequest request, StreamObserver<CountUnreadResponse> responseObserver) {
        responseObserver.onNext(CountUnreadResponse.newBuilder()
                .setUnreadCount(service.countUnread(request.getRecipient()))
                .build());
        responseObserver.onCompleted();
    }

    @Override
    public void markAsRead(MarkAsReadRequest request, StreamObserver<MarkAsReadResponse> responseObserver) {
        var notification = service.markAsRead(request.getNotificationId(), request.getRecipient());
        responseObserver.onNext(MarkAsReadResponse.newBuilder()
                .setNotification(ProtoMapper.toProto(notification))
                .build());
        responseObserver.onCompleted();
    }

    @Override
    public void markAllAsRead(MarkAllAsReadRequest request, StreamObserver<MarkAllAsReadResponse> responseObserver) {
        int updated = service.markAllAsRead(request.getRecipient());
        responseObserver.onNext(MarkAllAsReadResponse.newBuilder().setUpdatedCount(updated).build());
        responseObserver.onCompleted();
    }

    /**
     * Server streaming : émet chaque nouvelle notification du destinataire jusqu'à ce que le client
     * annule l'appel ou dépasse son deadline. Le flux ne renvoie pas l'historique (voir ListNotifications).
     */
    @Override
    public void streamNotifications(StreamNotificationsRequest request,
                                    StreamObserver<Notification> responseObserver) {
        String recipient = request.getRecipient();
        NotificationService.requireRecipient(recipient);

        ServerCallStreamObserver<Notification> stream = (ServerCallStreamObserver<Notification>) responseObserver;
        Object lock = new Object();
        AtomicBoolean closed = new AtomicBoolean(false);
        AtomicReference<Runnable> unsubscribe = new AtomicReference<>(() -> { });

        stream.setOnCancelHandler(() -> {
            closed.set(true);
            unsubscribe.get().run();
            log.info("Flux de notifications de {} fermé par le client", recipient);
        });

        Consumer<NotificationEntity> emitter = notification -> {
            synchronized (lock) {
                if (closed.get() || stream.isCancelled()) {
                    return;
                }
                stream.onNext(ProtoMapper.toProto(notification));
            }
        };
        unsubscribe.set(publisher.subscribe(recipient, emitter));
        if (closed.get()) {
            // Annulé pendant l'abonnement : le gestionnaire d'annulation a pu voir l'ancienne action
            unsubscribe.get().run();
            return;
        }
        log.info("Flux de notifications ouvert pour {}", recipient);
    }
}
