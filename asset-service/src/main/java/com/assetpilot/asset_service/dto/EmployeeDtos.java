package com.assetpilot.asset_service.dto;

import com.assetpilot.asset_service.domain.Employee;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class EmployeeDtos {

    private EmployeeDtos() {
    }

    @Schema(name = "EmployeeRequest",
            example = """
                    {"firstName":"Sarra","lastName":"Ben Salah",
                     "email":"sarra.bensalah@assetpilot.tn","department":"Finance","jobTitle":"Comptable"}
                    """)
    public record EmployeeRequest(
            @Schema(example = "Sarra", minLength = 1, maxLength = 60,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Size(max = 60) String firstName,
            @Schema(example = "Ben Salah", minLength = 1, maxLength = 60,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Size(max = 60) String lastName,
            @Schema(example = "sarra.bensalah@assetpilot.tn", format = "email", minLength = 1, maxLength = 120,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank @Email @Size(max = 120) String email,
            @Schema(example = "Finance", maxLength = 80) @Size(max = 80) String department,
            @Schema(example = "Comptable", maxLength = 80) @Size(max = 80) String jobTitle
    ) {
    }

    @Schema(name = "EmployeeResponse",
            example = """
                    {"id":1,"firstName":"Sarra","lastName":"Ben Salah",
                     "email":"sarra.bensalah@assetpilot.tn","department":"Finance","jobTitle":"Comptable"}
                    """)
    public record EmployeeResponse(
            Long id,
            String firstName,
            String lastName,
            String email,
            String department,
            String jobTitle
    ) {
        public static EmployeeResponse from(Employee e) {
            return new EmployeeResponse(e.getId(), e.getFirstName(), e.getLastName(), e.getEmail(),
                    e.getDepartment(), e.getJobTitle());
        }
    }
}
