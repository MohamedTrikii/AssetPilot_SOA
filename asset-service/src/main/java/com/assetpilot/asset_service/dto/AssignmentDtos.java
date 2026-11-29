package com.assetpilot.asset_service.dto;

import com.assetpilot.asset_service.domain.Assignment;
import com.assetpilot.asset_service.domain.AssignmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class AssignmentDtos {

    private AssignmentDtos() {
    }

    @Schema(name = "AssignmentRequest",
            example = """
                    {"equipmentId":2,"employeeId":1,"assignedAt":"2026-11-19","notes":"Poste de travail principal"}
                    """)
    public record AssignmentRequest(
            @Schema(example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull Long equipmentId,
            @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull Long employeeId,
            @Schema(example = "2026-11-19", format = "date", description = "Optionnel; aujourd'hui ou une date passée. "
                    + "Par défaut : aujourd'hui.")
            @PastOrPresent LocalDate assignedAt,
            @Schema(example = "Poste de travail principal", maxLength = 500) @Size(max = 500) String notes
    ) {
    }

    @Schema(name = "ReturnAssignmentRequest",
            example = """
                    {"returnedAt":"2026-11-24","notes":"Équipement restitué"}
                    """)
    public record ReturnAssignmentRequest(
            @Schema(example = "2026-11-24", format = "date", description = "Optionnel; aujourd'hui ou une date passée. "
                    + "Par défaut : aujourd'hui.")
            @PastOrPresent LocalDate returnedAt,
            @Schema(example = "Équipement restitué", maxLength = 500) @Size(max = 500) String notes
    ) {
    }

    @Schema(name = "AssignmentResponse",
            example = """
                    {"id":5,"equipmentId":2,"assetTag":"AST-010","employeeId":1,"employeeName":"Sarra Ben Salah",
                     "assignedAt":"2026-11-19","returnedAt":null,"status":"ACTIVE",
                     "notes":"Poste de travail principal"}
                    """)
    public record AssignmentResponse(
            Long id,
            Long equipmentId,
            String assetTag,
            Long employeeId,
            String employeeName,
            LocalDate assignedAt,
            LocalDate returnedAt,
            AssignmentStatus status,
            String notes
    ) {
        public static AssignmentResponse from(Assignment a) {
            return new AssignmentResponse(a.getId(), a.getEquipment().getId(), a.getEquipment().getAssetTag(),
                    a.getEmployee().getId(), a.getEmployee().getFullName(), a.getAssignedAt(), a.getReturnedAt(),
                    a.getStatus(), a.getNotes());
        }
    }
}
