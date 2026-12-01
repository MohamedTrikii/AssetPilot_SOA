package com.assetpilot.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Canaux choisis par un destinataire (US-072) : notification dans l'application et/ou email. */
@Entity
@Table(name = "notification_preferences")
public class NotificationPreferenceEntity {

    @Id
    @Column(length = 64)
    private String recipient;

    @Column(nullable = false)
    private boolean inApp;

    @Column(nullable = false)
    private boolean email;

    @Column(length = 254)
    private String emailAddress;

    @Column(nullable = false)
    private Instant updatedAt;

    protected NotificationPreferenceEntity() {
    }

    public NotificationPreferenceEntity(String recipient, boolean inApp, boolean email, String emailAddress,
                                        Instant updatedAt) {
        this.recipient = recipient;
        update(inApp, email, emailAddress, updatedAt);
    }

    public void update(boolean inApp, boolean email, String emailAddress, Instant updatedAt) {
        this.inApp = inApp;
        this.email = email;
        this.emailAddress = emailAddress;
        this.updatedAt = updatedAt;
    }

    public String getRecipient() {
        return recipient;
    }

    public boolean isInApp() {
        return inApp;
    }

    public boolean isEmail() {
        return email;
    }

    public String getEmailAddress() {
        return emailAddress;
    }
}
