package com.assetpilot.asset_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

/**
 * DTOs exposés en REST pour les flux inter-services (Warranty SOAP, Maintenance gRPC).
 */
public final class MaintenanceDtos {

    private MaintenanceDtos() {
    }

    /** Statuts d'intervention exposés en REST (miroir du contrat gRPC). */
    public enum InterventionState {
        SCHEDULED,
        IN_PROGRESS,
        COMPLETED,
        CANCELLED
    }

    @Schema(name = "WarrantyCoverage", description = "Résultat de CheckWarranty (Warranty Service, SOAP)",
            example = """
                    {"assetTag":"AST-010","covered":true,"status":"ACTIVE","expiryDate":"2027-01-15",
                     "coverageType":"STANDARD","message":"Garantie active","verified":true}
                    """)
    public record WarrantyCoverage(
            String assetTag,
            @Schema(description = "true si une garantie active couvre l'équipement aujourd'hui") boolean covered,
            @Schema(example = "ACTIVE", description = "Statuts SOAP : ACTIVE, EXPIRED, VOIDED, PENDING. "
                    + "Le service Asset peut aussi retourner NOT_FOUND ou UNKNOWN.",
                    allowableValues = {"ACTIVE", "EXPIRED", "VOIDED", "PENDING", "NOT_FOUND", "UNKNOWN"})
            String status,
            @Schema(example = "2027-01-15", format = "date")
            LocalDate expiryDate,
            @Schema(example = "STANDARD", allowableValues = {"STANDARD", "PREMIUM", "EXTENDED", "PARTS_ONLY", "LABOR_ONLY"})
            String coverageType,
            String message,
            @Schema(description = "false si le Warranty Service n'a pas pu répondre (valeur de repli)")
            boolean verified
    ) {
    }

    @Schema(name = "WarrantyDetails", description = "Résultat de GetWarrantyDetails (Warranty Service, SOAP)",
            example = """
                    {"id":"W-010","assetTag":"AST-010","contractNumber":"CNT-010","provider":"AssetCare",
                     "startDate":"2025-01-15","endDate":"2027-01-15","status":"ACTIVE",
                     "coverageType":"STANDARD","slaLevel":"NEXT_BUSINESS_DAY","terms":"Support matériel",
                     "supportContact":"support@example.test"}
                    """)
    public record WarrantyDetails(
            String id,
            String assetTag,
            String contractNumber,
            String provider,
            @Schema(example = "2025-01-15", format = "date")
            LocalDate startDate,
            @Schema(example = "2027-01-15", format = "date")
            LocalDate endDate,
            @Schema(example = "ACTIVE", allowableValues = {"ACTIVE", "EXPIRED", "VOIDED", "PENDING"})
            String status,
            @Schema(example = "STANDARD", allowableValues = {"STANDARD", "PREMIUM", "EXTENDED", "PARTS_ONLY", "LABOR_ONLY"})
            String coverageType,
            @Schema(example = "NEXT_BUSINESS_DAY", description = "Texte libre dans le contrat XSD")
            String slaLevel,
            String terms,
            String supportContact
    ) {
    }

    @Schema(name = "CreateMaintenanceRequest",
            example = """
                    {"description":"L'écran clignote au démarrage","scheduledAt":"2026-12-10T09:00:00Z"}
                    """)
    public record CreateMaintenanceRequest(
            @Schema(example = "L'écran clignote au démarrage", minLength = 1, maxLength = 1000,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Size(max = 1000) String description,
            @Schema(example = "2026-12-10T09:00:00Z", format = "date-time",
                    description = "Optionnel; doit être dans le futur pour planifier directement l'intervention")
            @Future Instant scheduledAt
    ) {
    }

    @Schema(name = "ScheduleInterventionRequest",
            example = """
                    {"scheduledAt":"2026-12-10T09:00:00Z"}
                    """)
    public record ScheduleInterventionRequest(
            @Schema(example = "2026-12-10T09:00:00Z", format = "date-time",
                    description = "Obligatoire et doit être dans le futur",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull @Future Instant scheduledAt
    ) {
    }

    @Schema(name = "UpdateInterventionStatusRequest",
            example = """
                    {"status":"IN_PROGRESS"}
                    """)
    public record UpdateInterventionStatusRequest(
            @Schema(example = "IN_PROGRESS", allowableValues = {"SCHEDULED", "IN_PROGRESS", "COMPLETED", "CANCELLED"},
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull InterventionState status
    ) {
    }

    @Schema(name = "MaintenanceRequestInfo",
            example = """
                    {"id":"REQ-010","assetTag":"AST-010","description":"L'écran clignote au démarrage",
                     "createdAt":"2026-11-25T00:00:00Z","status":"OPEN"}
                    """)
    public record MaintenanceRequestInfo(
            String id,
            String assetTag,
            String description,
            Instant createdAt,
            @Schema(description = "Valeurs du contrat gRPC MaintenanceRequestStatus",
                    allowableValues = {"UNSPECIFIED", "OPEN", "SCHEDULED", "RESOLVED", "CANCELLED"})
            String status
    ) {
    }

    @Schema(name = "InterventionInfo",
            example = """
                    {"id":"INT-010","maintenanceRequestId":"REQ-010","assetTag":"AST-010",
                     "scheduledAt":"2026-12-10T09:00:00Z","status":"SCHEDULED"}
                    """)
    public record InterventionInfo(
            String id,
            String maintenanceRequestId,
            String assetTag,
            Instant scheduledAt,
            InterventionState status
    ) {
    }

    @Schema(name = "InterventionStatusEvent",
            example = """
                    {"interventionId":"INT-010","previousStatus":"SCHEDULED",
                     "currentStatus":"IN_PROGRESS","changedAt":"2026-12-10T09:00:00Z"}
                    """)
    public record InterventionStatusEvent(
            String interventionId,
            InterventionState previousStatus,
            InterventionState currentStatus,
            Instant changedAt
    ) {
    }

    // -------------------------------------------------------------------------
    // US-121 : ListExpiringWarranties
    // -------------------------------------------------------------------------

    /**
     * Un contrat de garantie dont l'expiration approche, enrichi des données de l'équipement.
     */
    @Schema(name = "ExpiringWarrantyItem",
            description = "Garantie expirant bientôt (issue du SOAP ListExpiringWarranties)")
    public record ExpiringWarrantyItem(
            @Schema(description = "Identifiant Asset (assetTag)", example = "AST-001")
            String assetId,
            @Schema(description = "Identifiant interne de la garantie", example = "WAR-001")
            String warrantyId,
            @Schema(example = "CNT-001")
            String contractNumber,
            @Schema(example = "Dell Technologies Partner Care")
            String provider,
            @Schema(example = "2026-12-15", format = "date")
            LocalDate endDate,
            @Schema(example = "ACTIVE", allowableValues = {"ACTIVE", "EXPIRED", "VOIDED", "PENDING"})
            String status,
            @Schema(example = "PREMIUM", allowableValues = {"STANDARD", "PREMIUM", "EXTENDED", "PARTS_ONLY", "LABOR_ONLY"})
            String coverageType,
            @Schema(example = "24/7 4h On-site Support")
            String slaLevel,
            @Schema(description = "Nom de l'équipement (depuis Asset Service)", example = "Laptop Dell Latitude 5440")
            String equipmentName,
            @Schema(description = "Type d'équipement", example = "LAPTOP")
            String equipmentType
    ) {
        /** Constructeur depuis le SOAP, sans enrichissement local (champs équipement null). */
        public ExpiringWarrantyItem(String assetId, String warrantyId, String contractNumber, String provider,
                                    LocalDate endDate, String status, String coverageType, String slaLevel) {
            this(assetId, warrantyId, contractNumber, provider, endDate, status, coverageType, slaLevel, null, null);
        }
    }

    @Schema(name = "MaintenanceTicket",
            description = "Résultat du flux Asset → Warranty (SOAP) → Maintenance (gRPC)",
            example = """
                    {"equipmentId":42,"assetTag":"AST-010",
                     "warranty":{"assetTag":"AST-010","covered":true,"status":"ACTIVE",
                     "expiryDate":"2027-01-15","coverageType":"STANDARD",
                     "message":"Garantie active","verified":true},
                     "maintenanceRequest":{"id":"REQ-010","assetTag":"AST-010",
                     "description":"L'écran clignote au démarrage",
                     "createdAt":"2026-11-25T00:00:00Z","status":"OPEN"},
                     "intervention":null}
                    """)
    public record MaintenanceTicket(
            Long equipmentId,
            String assetTag,
            WarrantyCoverage warranty,
            MaintenanceRequestInfo maintenanceRequest,
            @Schema(description = "Présente uniquement si scheduledAt a été fourni") InterventionInfo intervention
    ) {
    }
}
