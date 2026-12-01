package com.assetpilot.asset_service.dto;

import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentResponse;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceRequestInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** Portail employé (US-070) : mes équipements et mes tickets. */
public final class PortalDtos {

    private PortalDtos() {
    }

    @Schema(name = "MyEquipment", description = "Équipement actuellement affecté à l'employé connecté")
    public record MyEquipment(
            @Schema(description = "Affectation en cours", example = "7") Long assignmentId,
            @Schema(example = "2026-11-19") LocalDate assignedAt,
            EquipmentResponse equipment
    ) {
    }

    @Schema(name = "MyTicket", description = "Demande de maintenance déclarée par l'employé ou portant sur l'un de ses équipements")
    public record MyTicket(
            @Schema(description = "Équipement concerné, null s'il n'existe plus", nullable = true, example = "1")
            Long equipmentId,
            @Schema(nullable = true, example = "Laptop Dell Latitude 5440") String equipmentName,
            MaintenanceRequestInfo maintenanceRequest,
            @Schema(description = "Dernière intervention, null si aucune n'est encore planifiée : le fil de messages "
                    + "s'ouvre depuis l'intervention", nullable = true)
            InterventionInfo latestIntervention,
            @Schema(description = "true si l'employé a lui-même déclaré la panne") boolean declaredByMe
    ) {
    }
}
