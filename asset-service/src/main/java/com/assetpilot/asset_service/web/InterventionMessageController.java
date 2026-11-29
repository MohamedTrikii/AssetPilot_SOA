package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.dto.MessageDtos.MessageView;
import com.assetpilot.asset_service.dto.MessageDtos.PostMessageRequest;
import com.assetpilot.asset_service.service.InterventionMessagingService;
import com.assetpilot.asset_service.service.InterventionMessagingService.Caller;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Messagerie employé ↔ service IT attachée aux interventions (US-069), relayée vers le Notification
 * Service en gRPC. Identité : en-têtes ajoutés par la Gateway (retirés des requêtes clientes).
 * Sans sécurité activée (aucune identité), l'appelant est traité comme le service IT.
 */
@RestController
@RequestMapping("/api/v1/interventions/{interventionId}/messages")
@Tag(name = "Messagerie", description = "Fil de discussion entre l'employé et le service IT, par intervention")
public class InterventionMessageController {

    private final InterventionMessagingService messaging;

    public InterventionMessageController(InterventionMessagingService messaging) {
        this.messaging = messaging;
    }

    static Caller caller(String roles, String employeeId, String userName) {
        String name = userName == null || userName.isBlank() ? null : userName.strip();
        if (roles == null) {
            return new Caller(true, null, name);
        }
        boolean itStaff = Arrays.stream(roles.split(",")).map(String::trim)
                .anyMatch(role -> role.equals("IT_AGENT") || role.equals("ADMIN"));
        if (itStaff) {
            return new Caller(true, null, name);
        }
        if (employeeId != null && employeeId.matches("[1-9][0-9]{0,18}")) {
            return new Caller(false, Long.valueOf(employeeId), name);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte n'est relié à aucun employé");
    }

    @GetMapping
    @Operation(summary = "Lire le fil de l'intervention (du plus ancien au plus récent)")
    @ApiResponse(responseCode = "403", description = "Ni service IT, ni détenteur de l'équipement",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ApiProblemResponse.class)))
    public List<MessageView> list(
            @PathVariable String interventionId,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Name", required = false) String userName) {
        return messaging.list(interventionId, caller(roles, employeeId, userName));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Écrire dans le fil ; l'autre partie est notifiée en temps réel")
    @ApiResponse(responseCode = "403", description = "Ni service IT, ni détenteur de l'équipement",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ApiProblemResponse.class)))
    public MessageView send(
            @PathVariable String interventionId,
            @Valid @RequestBody PostMessageRequest request,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Name", required = false) String userName) {
        return messaging.send(interventionId, request.body(), caller(roles, employeeId, userName));
    }
}
