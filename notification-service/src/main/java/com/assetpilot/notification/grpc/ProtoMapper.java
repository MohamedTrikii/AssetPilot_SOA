package com.assetpilot.notification.grpc;

import com.assetpilot.notification.model.InterventionMessageEntity;
import com.assetpilot.notification.proto.v1.InterventionMessage;

import com.assetpilot.notification.model.NotificationEntity;
import com.assetpilot.notification.proto.v1.Notification;
import com.assetpilot.notification.proto.v1.NotificationCategory;
import com.google.protobuf.Timestamp;

import java.time.Instant;

/** Conversion entités ↔ messages Protocol Buffers. */
final class ProtoMapper {

    private ProtoMapper() {
    }

    static Notification toProto(NotificationEntity entity) {
        Notification.Builder builder = Notification.newBuilder()
                .setId(entity.getId())
                .setRecipient(entity.getRecipient())
                .setCategory(toProto(entity.getCategory()))
                .setEventType(entity.getEventType())
                .setTitle(entity.getTitle())
                .setMessage(entity.getMessage())
                .setAssetId(nullToEmpty(entity.getAssetId()))
                .setReferenceId(nullToEmpty(entity.getReferenceId()))
                .setCreatedAt(toTimestamp(entity.getCreatedAt()))
                .setRead(entity.isRead());
        if (entity.getReadAt() != null) {
            builder.setReadAt(toTimestamp(entity.getReadAt()));
        }
        return builder.build();
    }

    static InterventionMessage toProto(InterventionMessageEntity entity) {
        return InterventionMessage.newBuilder()
                .setId(entity.getId())
                .setInterventionId(entity.getInterventionId())
                .setAssetId(nullToEmpty(entity.getAssetId()))
                .setAuthor(entity.getAuthor())
                .setAuthorName(nullToEmpty(entity.getAuthorName()))
                .setBody(entity.getBody())
                .setCreatedAt(toTimestamp(entity.getCreatedAt()))
                .build();
    }

    static NotificationCategory toProto(com.assetpilot.notification.model.NotificationCategory category) {
        return switch (category) {
            case MAINTENANCE -> NotificationCategory.NOTIFICATION_CATEGORY_MAINTENANCE;
            case ASSIGNMENT -> NotificationCategory.NOTIFICATION_CATEGORY_ASSIGNMENT;
            case MESSAGE -> NotificationCategory.NOTIFICATION_CATEGORY_MESSAGE;
        };
    }

    static Timestamp toTimestamp(Instant instant) {
        return Timestamp.newBuilder()
                .setSeconds(instant.getEpochSecond())
                .setNanos(instant.getNano())
                .build();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
