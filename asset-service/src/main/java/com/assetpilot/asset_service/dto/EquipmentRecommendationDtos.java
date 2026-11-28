package com.assetpilot.asset_service.dto;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

public final class EquipmentRecommendationDtos {

    private EquipmentRecommendationDtos() {
    }

    @Schema(name = "EquipmentRecommendationsResponse",
            description = "Recommandations consultatives d'équipements disponibles, sans réservation.")
    public record RecommendationsResponse(
            EquipmentType requestedType,
            int limit,
            List<Recommendation> recommendations
    ) {
    }

    @Schema(name = "EquipmentRecommendation")
    public record Recommendation(
            int rank,
            RecommendedEquipment equipment,
            List<Reason> reasons
    ) {
    }

    @Schema(name = "RecommendedEquipment")
    public record RecommendedEquipment(
            Long id,
            String assetTag,
            String name,
            EquipmentType type,
            String brand,
            String model,
            LocalDate purchaseDate,
            EquipmentStatus status
    ) {
        public static RecommendedEquipment from(Equipment equipment) {
            return new RecommendedEquipment(equipment.getId(), equipment.getAssetTag(), equipment.getName(),
                    equipment.getType(), equipment.getBrand(), equipment.getModel(),
                    equipment.getPurchaseDate(), equipment.getStatus());
        }
    }

    @Schema(name = "EquipmentRecommendationReasonCode",
            allowableValues = {"TYPE_MATCH", "AVAILABLE", "PURCHASE_DATE_KNOWN", "PURCHASE_DATE_UNKNOWN"})
    public enum ReasonCode {
        TYPE_MATCH,
        AVAILABLE,
        PURCHASE_DATE_KNOWN,
        PURCHASE_DATE_UNKNOWN
    }

    @Schema(name = "EquipmentRecommendationReason")
    public record Reason(
            ReasonCode code,
            String detail
    ) {
    }
}
