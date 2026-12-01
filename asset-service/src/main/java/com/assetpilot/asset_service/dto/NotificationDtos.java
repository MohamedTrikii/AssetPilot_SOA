package com.assetpilot.asset_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/** Notifications relayées depuis le Notification Service (gRPC) vers le front-end. */
public final class NotificationDtos {

    private NotificationDtos() {
    }

    @Schema(name = "Notification", description = "Notification d'un employé ou du service IT")
    public record NotificationView(
            String id,
            @Schema(description = "Destinataire : it-service ou employee:<id>", example = "employee:1")
            String recipient,
            @Schema(description = "MAINTENANCE ou ASSIGNMENT", example = "MAINTENANCE")
            String category,
            @Schema(description = "Type de l'événement d'origine", example = "maintenance.intervention.completed")
            String eventType,
            @Schema(example = "Intervention terminée")
            String title,
            @Schema(example = "La maintenance de votre équipement AST-001 est terminée.")
            String message,
            @Schema(description = "assetTag de l'équipement concerné, null si aucun", example = "AST-001")
            String assetId,
            @Schema(description = "Intervention, demande ou affectation concernée, null si aucune")
            String referenceId,
            Instant createdAt,
            boolean read,
            Instant readAt
    ) {
    }

    @Schema(name = "NotificationList")
    public record NotificationList(List<NotificationView> notifications, long unreadCount) {
    }

    @Schema(name = "UnreadCount")
    public record UnreadCount(long unreadCount) {
    }

    @Schema(name = "MarkAllAsReadResult")
    public record MarkAllAsReadResult(long updatedCount) {
    }

    @Schema(name = "NotificationPreferences", description = "Canaux de notification de l'utilisateur courant (US-072)")
    public record NotificationPreferencesView(
            @Schema(description = "Destinataire", example = "employee:1") String recipient,
            @Schema(description = "Notification dans l'application (cloche)", example = "true") boolean inApp,
            @Schema(description = "Copie par email", example = "true") boolean email,
            @Schema(description = "Adresse de réception, null si aucune", example = "sami.benali@assetpilot.tn",
                    nullable = true) String emailAddress
    ) {
    }

    @Schema(name = "UpdateNotificationPreferences")
    public record UpdatePreferencesRequest(
            @Schema(description = "Notification dans l'application", example = "true") boolean inApp,
            @Schema(description = "Copie par email", example = "true") boolean email,
            @Schema(description = "Adresse de réception ; vide : adresse de la fiche employé (ou du service IT)",
                    example = "sami.benali@assetpilot.tn", nullable = true)
            @jakarta.validation.constraints.Size(max = 254) String emailAddress
    ) {
    }
}
