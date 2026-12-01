package com.assetpilot.asset_service.client;

import com.assetpilot.asset_service.dto.MessageDtos.MessageView;
import com.assetpilot.notification.proto.v1.InterventionMessage;
import com.assetpilot.notification.proto.v1.ListMessagesRequest;
import com.assetpilot.notification.proto.v1.SendMessageRequest;
import java.util.List;

import com.assetpilot.asset_service.dto.NotificationDtos.NotificationList;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationPreferencesView;
import com.assetpilot.notification.proto.v1.GetPreferencesRequest;
import com.assetpilot.notification.proto.v1.NotificationPreferences;
import com.assetpilot.asset_service.dto.NotificationDtos.NotificationView;
import com.assetpilot.asset_service.exception.RemoteServiceException;
import com.assetpilot.notification.proto.v1.CountUnreadRequest;
import com.assetpilot.notification.proto.v1.ListNotificationsRequest;
import com.assetpilot.notification.proto.v1.ListNotificationsResponse;
import com.assetpilot.notification.proto.v1.MarkAllAsReadRequest;
import com.assetpilot.notification.proto.v1.MarkAsReadRequest;
import com.assetpilot.notification.proto.v1.Notification;
import com.assetpilot.notification.proto.v1.NotificationServiceGrpc;
import com.assetpilot.notification.proto.v1.StreamNotificationsRequest;
import com.google.protobuf.Timestamp;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.ClientCallStreamObserver;
import io.grpc.stub.ClientResponseObserver;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Client gRPC du Notification Service (US-068) : le navigateur ne parle pas gRPC, l'Asset Service
 * relaie les notifications en REST et en Server-Sent Events.
 */
@Component
public class NotificationGrpcClient {

    public static final String SERVICE_NAME = "notification-service";

    @GrpcClient("notification")
    private NotificationServiceGrpc.NotificationServiceBlockingStub blockingStub;

    @GrpcClient("notification")
    private NotificationServiceGrpc.NotificationServiceStub asyncStub;

    private final Duration deadline;
    private final Duration streamDeadline;

    public NotificationGrpcClient(@Value("${assetpilot.notification.deadline:3s}") Duration deadline,
                                  @Value("${assetpilot.notification.stream-deadline:30m}") Duration streamDeadline) {
        this.deadline = deadline;
        this.streamDeadline = streamDeadline;
    }

    private NotificationServiceGrpc.NotificationServiceBlockingStub stub() {
        return blockingStub.withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS);
    }

    public NotificationList list(String recipient, boolean unreadOnly, int limit) {
        try {
            ListNotificationsResponse response = stub().listNotifications(ListNotificationsRequest.newBuilder()
                    .setRecipient(recipient).setUnreadOnly(unreadOnly).setLimit(limit).build());
            return new NotificationList(response.getNotificationsList().stream().map(NotificationGrpcClient::toView)
                    .toList(), response.getUnreadCount());
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    public long countUnread(String recipient) {
        try {
            return stub().countUnread(CountUnreadRequest.newBuilder().setRecipient(recipient).build()).getUnreadCount();
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    public NotificationView markAsRead(String notificationId, String recipient) {
        try {
            return toView(stub().markAsRead(MarkAsReadRequest.newBuilder()
                    .setNotificationId(notificationId).setRecipient(recipient).build()).getNotification());
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    public long markAllAsRead(String recipient) {
        try {
            return stub().markAllAsRead(MarkAllAsReadRequest.newBuilder().setRecipient(recipient).build())
                    .getUpdatedCount();
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    /**
     * Ouvre le flux gRPC StreamNotifications.
     *
     * @return action qui annule l'appel gRPC (client HTTP déconnecté)
     */
    public Runnable stream(String recipient, Consumer<NotificationView> onNotification,
                           Consumer<RemoteServiceException> onError, Runnable onCompleted) {
        AtomicReference<ClientCallStreamObserver<StreamNotificationsRequest>> call = new AtomicReference<>();
        asyncStub.withDeadlineAfter(streamDeadline.toMillis(), TimeUnit.MILLISECONDS).streamNotifications(
                StreamNotificationsRequest.newBuilder().setRecipient(recipient).build(),
                new ClientResponseObserver<StreamNotificationsRequest, Notification>() {
                    @Override
                    public void beforeStart(ClientCallStreamObserver<StreamNotificationsRequest> requestStream) {
                        call.set(requestStream);
                    }

                    @Override
                    public void onNext(Notification value) {
                        onNotification.accept(toView(value));
                    }

                    @Override
                    public void onError(Throwable t) {
                        Status status = Status.fromThrowable(t);
                        // Annulation par nous-mêmes, ou fin normale du flux au deadline : le navigateur se reconnecte
                        if (status.getCode() == Status.Code.CANCELLED
                                || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                            onCompleted.run();
                            return;
                        }
                        onError.accept(translate(status.asRuntimeException()));
                    }

                    @Override
                    public void onCompleted() {
                        onCompleted.run();
                    }
                });
        return () -> {
            ClientCallStreamObserver<StreamNotificationsRequest> observer = call.get();
            if (observer != null) {
                observer.cancel("Client HTTP déconnecté", null);
            }
        };
    }

    static RemoteServiceException translate(StatusRuntimeException e) {
        Status.Code code = e.getStatus().getCode();
        HttpStatus http = switch (code) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST;
            case DEADLINE_EXCEEDED -> HttpStatus.GATEWAY_TIMEOUT;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.BAD_GATEWAY;
        };
        String description = e.getStatus().getDescription();
        String message = switch (code) {
            case UNAVAILABLE -> "Le Notification Service est injoignable";
            case DEADLINE_EXCEEDED -> "Le Notification Service n'a pas répondu avant le deadline";
            default -> description != null ? description : code.name();
        };
        return new RemoteServiceException(SERVICE_NAME, http, code.name(), message, e);
    }

    /** Ajoute un message au fil d'une intervention (US-069) ; notify reçoit une notification. */
    public MessageView sendMessage(String interventionId, String assetId, String author, String authorName,
                                   String body, String notify) {
        try {
            return toView(stub().sendMessage(SendMessageRequest.newBuilder()
                    .setInterventionId(interventionId)
                    .setAssetId(nullToEmpty(assetId))
                    .setAuthor(author)
                    .setAuthorName(nullToEmpty(authorName))
                    .setBody(body)
                    .setNotify(nullToEmpty(notify))
                    .build()), author);
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    /** Fil d'une intervention ; {@code viewer} sert à marquer les messages de l'utilisateur courant. */
    public List<MessageView> listMessages(String interventionId, String viewer) {
        try {
            return stub().listMessages(ListMessagesRequest.newBuilder()
                            .setInterventionId(interventionId).setLimit(200).build())
                    .getMessagesList().stream().map(m -> toView(m, viewer)).toList();
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    /** Canaux de notification d'un destinataire (US-072). */
    public NotificationPreferencesView getPreferences(String recipient) {
        try {
            return toView(stub().getPreferences(GetPreferencesRequest.newBuilder().setRecipient(recipient).build()));
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    public NotificationPreferencesView updatePreferences(String recipient, boolean inApp, boolean email,
                                                         String emailAddress) {
        try {
            return toView(stub().updatePreferences(NotificationPreferences.newBuilder()
                    .setRecipient(recipient).setInApp(inApp).setEmail(email)
                    .setEmailAddress(nullToEmpty(emailAddress)).build()));
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    static NotificationPreferencesView toView(NotificationPreferences p) {
        return new NotificationPreferencesView(p.getRecipient(), p.getInApp(), p.getEmail(),
                emptyToNull(p.getEmailAddress()));
    }

    static MessageView toView(InterventionMessage m, String viewer) {
        return new MessageView(m.getId(), m.getInterventionId(), emptyToNull(m.getAssetId()), m.getAuthor(),
                emptyToNull(m.getAuthorName()), m.getBody(), toInstant(m.getCreatedAt()), m.getAuthor().equals(viewer));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    static NotificationView toView(Notification n) {
        return new NotificationView(n.getId(), n.getRecipient(),
                n.getCategory().name().replace("NOTIFICATION_CATEGORY_", ""), n.getEventType(), n.getTitle(),
                n.getMessage(), emptyToNull(n.getAssetId()), emptyToNull(n.getReferenceId()),
                toInstant(n.getCreatedAt()), n.getRead(), n.hasReadAt() ? toInstant(n.getReadAt()) : null);
    }

    private static Instant toInstant(Timestamp t) {
        return Instant.ofEpochSecond(t.getSeconds(), t.getNanos());
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
