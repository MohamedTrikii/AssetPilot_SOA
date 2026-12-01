package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.dto.PortalDtos.MyEquipment;
import com.assetpilot.asset_service.dto.PortalDtos.MyTicket;
import com.assetpilot.asset_service.service.EmployeePortalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Portail employé (US-070) : données de l'employé connecté, identifié par la Gateway ({@code X-Employee-Id}).
 * Sans sécurité (aucune identité transmise), le paramètre {@code employeeId} choisit l'employé.
 */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Employee portal", description = "Portail employé : mes équipements et mes tickets (US-070)")
public class EmployeePortalController {

    private final EmployeePortalService portal;

    public EmployeePortalController(EmployeePortalService portal) {
        this.portal = portal;
    }

    /** Employé courant : celui de la Gateway, ou le paramètre {@code employeeId} sans sécurité. */
    static Long currentEmployee(String rolesHeader, String employeeIdHeader, Long requested) {
        if (rolesHeader == null) {
            if (requested == null || requested < 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "employeeId est obligatoire quand la sécurité est désactivée");
            }
            return requested;
        }
        if (employeeIdHeader != null && employeeIdHeader.matches("[1-9][0-9]{0,18}")) {
            return Long.valueOf(employeeIdHeader);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte n'est relié à aucun employé");
    }

    @GetMapping("/equipments")
    @Operation(summary = "Mes équipements : ceux qui me sont actuellement affectés")
    @ApiResponse(responseCode = "403", description = "Compte relié à aucun employé",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ApiProblemResponse.class)))
    public List<MyEquipment> myEquipments(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @Parameter(description = "Sans sécurité seulement", example = "1")
            @RequestParam(name = "employeeId", required = false) Long requestedEmployee) {
        return portal.myEquipments(currentEmployee(roles, employeeId, requestedEmployee));
    }

    @GetMapping("/tickets")
    @Operation(summary = "Mes tickets : demandes que j'ai déclarées ou qui portent sur mes équipements",
            description = "Les plus récentes d'abord, avec leur dernière intervention (statut, accès au fil de messages).")
    @ApiResponse(responseCode = "503", description = "Maintenance Service indisponible",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ApiProblemResponse.class)))
    public List<MyTicket> myTickets(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @Parameter(description = "Sans sécurité seulement", example = "1")
            @RequestParam(name = "employeeId", required = false) Long requestedEmployee) {
        return portal.myTickets(currentEmployee(roles, employeeId, requestedEmployee));
    }
}
