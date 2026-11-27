package com.assetpilot.asset_service.dto;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyCoverage;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class EquipmentDtos {

    private EquipmentDtos() {
    }

    @Schema(name = "WarrantyRegistrationRequest", description = "Données optionnelles pour enregistrer immédiatement la garantie")
    public record WarrantyRegistrationRequest(
            @Schema(example = "CONTRACT-DELL-2025-001")
            @NotBlank @Size(max = 64)
            String contractNumber,

            @Schema(example = "Dell Technologies Partner Care")
            @NotBlank @Size(max = 100)
            String provider,

            @Schema(example = "2025-01-15")
            @NotNull
            LocalDate startDate,

            @Schema(example = "2028-01-15")
            @NotNull
            LocalDate endDate,

            @Schema(example = "PREMIUM")
            String coverageType,

            @Schema(example = "24/7 4h On-site Support")
            String slaLevel,

            @Schema(example = "Couverture pièces et main d'œuvre")
            String terms,

            @Schema(example = "support-dell@partner.assetpilot.com")
            String supportContact
    ) {
    }

    @Schema(name = "EquipmentRequestStatus", description = "Statuts que les requêtes peuvent positionner manuellement")
    public enum EquipmentRequestStatus {
        AVAILABLE,
        RETIRED
    }

    @Schema(name = "EquipmentRequest", description = "Création ou mise à jour d'un équipement",
            example = """
                    {"assetTag":"AST-010","name":"Laptop Dell Latitude 5440","type":"LAPTOP",
                     "brand":"Dell","model":"Latitude 5440","serialNumber":"SN-DL-5440-010",
                     "purchaseDate":"2025-01-15","status":"AVAILABLE"}
                    """)
    public record EquipmentRequest(
            @Schema(example = "AST-010", description = "Obligatoire; lettres, chiffres, tiret et souligné",
                    minLength = 1, maxLength = 64, pattern = "^[A-Za-z0-9-_]+$",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Za-z0-9-_]+$", message = "caractères autorisés : lettres, chiffres, - et _")
            String assetTag,

            @Schema(example = "Laptop Dell Latitude 5440", minLength = 1, maxLength = 120,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Size(max = 120)
            String name,

            @Schema(example = "LAPTOP", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull
            EquipmentType type,

            @Schema(example = "Dell", maxLength = 60)
            @Size(max = 60)
            String brand,

            @Schema(example = "Latitude 5440", maxLength = 60)
            @Size(max = 60)
            String model,

            @Schema(example = "SN-DL-5440-010", minLength = 1, maxLength = 80,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Size(max = 80)
            String serialNumber,

            @Schema(example = "2025-01-15", format = "date", description = "Optionnel; aujourd'hui ou une date passée")
            @PastOrPresent
            LocalDate purchaseDate,

            @Schema(description = "Optionnel; seuls AVAILABLE et RETIRED sont acceptés en entrée. "
                    + "Sans valeur, la création utilise AVAILABLE.",
                    implementation = EquipmentRequestStatus.class, example = "AVAILABLE")
            EquipmentStatus status,

            @Schema(description = "Optionnel : informations pour enregistrer la garantie auprès du Warranty Service (US-055)")
            @Valid
            WarrantyRegistrationRequest warranty
    ) {
        public EquipmentRequest(String assetTag, String name, EquipmentType type, String brand,
                                String model, String serialNumber, LocalDate purchaseDate, EquipmentStatus status) {
            this(assetTag, name, type, brand, model, serialNumber, purchaseDate, status, null);
        }
    }

    @Schema(name = "EquipmentResponse",
            example = """
                    {"id":42,"assetTag":"AST-010","name":"Laptop Dell Latitude 5440","type":"LAPTOP",
                     "brand":"Dell","model":"Latitude 5440","serialNumber":"SN-DL-5440-010",
                     "purchaseDate":"2025-01-15","status":"AVAILABLE"}
                    """)
    public record EquipmentResponse(
            Long id,
            String assetTag,
            String name,
            EquipmentType type,
            String brand,
            String model,
            String serialNumber,
            LocalDate purchaseDate,
            EquipmentStatus status,
            @Schema(description = "Information de garantie optionnelle (enregistrée lors de la création)")
            WarrantyCoverage warranty
    ) {
        public EquipmentResponse(Long id, String assetTag, String name, EquipmentType type, String brand,
                                 String model, String serialNumber, LocalDate purchaseDate, EquipmentStatus status) {
            this(id, assetTag, name, type, brand, model, serialNumber, purchaseDate, status, null);
        }

        public static EquipmentResponse from(Equipment e) {
            return from(e, null);
        }

        public static EquipmentResponse from(Equipment e, WarrantyCoverage warranty) {
            return new EquipmentResponse(e.getId(), e.getAssetTag(), e.getName(), e.getType(), e.getBrand(),
                    e.getModel(), e.getSerialNumber(), e.getPurchaseDate(), e.getStatus(), warranty);
        }
    }
}
