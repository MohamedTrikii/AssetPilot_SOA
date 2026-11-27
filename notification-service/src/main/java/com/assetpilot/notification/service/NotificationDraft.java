package com.assetpilot.notification.service;

import com.assetpilot.notification.model.NotificationCategory;

/** Notification à créer pour un destinataire, calculée à partir d'un événement. */
public record NotificationDraft(
        String recipient,
        NotificationCategory category,
        String title,
        String message,
        String assetId,
        String referenceId
) {
}
