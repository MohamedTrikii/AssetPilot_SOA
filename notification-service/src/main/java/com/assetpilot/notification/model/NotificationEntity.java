package com.assetpilot.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "notifications")
public class NotificationEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 64)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationCategory category;

    @Column(nullable = false, length = 36)
    private String eventId;

    @Column(nullable = false, length = 80)
    private String eventType;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(length = 64)
    private String assetId;

    @Column(length = 64)
    private String referenceId;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant readAt;

    protected NotificationEntity() {
    }

    public NotificationEntity(String id, String recipient, NotificationCategory category, String eventId,
                              String eventType, String title, String message, String assetId,
                              String referenceId, Instant createdAt) {
        this.id = id;
        this.recipient = recipient;
        this.category = category;
        this.eventId = eventId;
        this.eventType = eventType;
        this.title = title;
        this.message = message;
        this.assetId = assetId;
        this.referenceId = referenceId;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getRecipient() {
        return recipient;
    }

    public NotificationCategory getCategory() {
        return category;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public String getAssetId() {
        return assetId;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public boolean isRead() {
        return readAt != null;
    }

    /** Marque la notification comme lue ; la première date de lecture est conservée. */
    public void markRead(Instant at) {
        if (readAt == null) {
            readAt = at;
        }
    }
}
