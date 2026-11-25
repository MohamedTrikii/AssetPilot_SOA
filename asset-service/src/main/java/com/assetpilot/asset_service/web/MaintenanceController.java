package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.config.MaintenanceClientProperties;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionState;
import com.assetpilot.asset_service.dto.MaintenanceDtos.ScheduleInterventionRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.UpdateInterventionStatusRequest;
import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.service.EquipmentService;
import com.assetpilot.asset_service.service.MaintenanceOrchestrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;

/**
 * Façade REST des opérations de maintenance, relayées vers le Maintenance Service en gRPC.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Maintenance", description = "Interventions de maintenance (relayées vers le Maintenance Service en gRPC)")
public class MaintenanceController {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceController.class);

    private final MaintenanceOrchestrationService orchestrationService;
    private final MaintenanceGrpcClient maintenanceClient;
    private final EquipmentService equipmentService;
    private final MaintenanceClientProperties properties;

    public MaintenanceController(MaintenanceOrchestrationService orchestrationService,
                                 MaintenanceGrpcClient maintenanceClient,
                                 EquipmentService equipmentService,
                                 MaintenanceClientProperties properties) {
        this.orchestrationService = orchestrationService;
        this.maintenanceClient = maintenanceClient;
        this.equipmentService = equipmentService;
        this.properties = properties;
    }

    @PostMapping("/maintenance-requests/{requestId}/interventions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Planifier une intervention pour une demande existante (gRPC ScheduleIntervention)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Intervention planifiée",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = InterventionInfo.class))),
            @ApiResponse(responseCode = "400", description = "Date de planification invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Demande ou intervention introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Transition ou règle métier refusée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse gRPC invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Maintenance Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai gRPC dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public InterventionInfo schedule(@PathVariable String requestId,
                                     @Valid @RequestBody ScheduleInterventionRequest request) {
        return orchestrationService.scheduleIntervention(requestId, request.scheduledAt());
    }

    @GetMapping("/interventions/{interventionId}")
    @Operation(summary = "Consulter une intervention (gRPC GetIntervention)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Intervention trouvée",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = InterventionInfo.class))),
            @ApiResponse(responseCode = "404", description = "Intervention introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse gRPC invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Maintenance Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai gRPC dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public InterventionInfo get(@PathVariable String interventionId) {
        return orchestrationService.getIntervention(interventionId);
    }

    @PatchMapping("/interventions/{interventionId}/status")
    @Operation(summary = "Faire évoluer le statut d'une intervention (gRPC UpdateInterventionStatus)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statut mis à jour",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = InterventionInfo.class))),
            @ApiResponse(responseCode = "400", description = "Statut ou corps invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Intervention introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Transition de statut refusée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse gRPC invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Maintenance Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai gRPC dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public InterventionInfo updateStatus(@PathVariable String interventionId,
                                         @Valid @RequestBody UpdateInterventionStatusRequest request) {
        return orchestrationService.updateInterventionStatus(interventionId, request.status());
    }

    /**
     * Relaie le flux gRPC server-streaming TrackInterventionStatus en Server-Sent Events.
     * Le flux se ferme quand l'intervention est COMPLETED ou CANCELLED.
     */
    @GetMapping(value = "/interventions/{interventionId}/status-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Suivre les changements de statut en temps réel (gRPC streaming → SSE)",
            description = """
                    Retourne un flux `text/event-stream`, pas un objet JSON. Un événement `status` contient un
                    `InterventionStatusEvent` (interventionId, previousStatus, currentStatus, changedAt).
                    Le flux émet `error` avec service, code et message si gRPC échoue après son ouverture,
                    puis se ferme. Il se ferme aussi aux statuts COMPLETED ou CANCELLED.

                    Exemple :
                    ```
                    event: status
                    data: {"interventionId":"INT-010","previousStatus":"SCHEDULED","currentStatus":"IN_PROGRESS","changedAt":"2026-12-10T09:00:00Z"}

                    event: error
                    data: {"service":"Maintenance Service","code":"UNAVAILABLE","message":"Service indisponible"}
                    ```

                    Les erreurs avant l'ouverture du flux restent des réponses HTTP Problem Details, notamment
                    404 si l'intervention n'existe pas et 502/503/504 en cas d'erreur gRPC.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Flux SSE ouvert; un événement error est suivi de la fermeture",
                    content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                            schema = @Schema(type = "string", format = "binary"),
                            examples = @ExampleObject(name = "Flux status et error", value = """
                                    event: status
                                    data: {"interventionId":"INT-010","previousStatus":"SCHEDULED","currentStatus":"IN_PROGRESS","changedAt":"2026-12-10T09:00:00Z"}

                                    event: error
                                    data: {"service":"Maintenance Service","code":"UNAVAILABLE","message":"Service indisponible"}
                                    """))),
            @ApiResponse(responseCode = "404", description = "Intervention introuvable avant l'ouverture du flux",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Erreur gRPC avant l'ouverture du flux",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Maintenance Service indisponible avant l'ouverture du flux",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai gRPC dépassé avant l'ouverture du flux",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne avant l'ouverture du flux",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public SseEmitter track(@PathVariable String interventionId) {
        // Appel unaire préalable : renvoie un vrai 404 si l'intervention n'existe pas
        String assetTag = orchestrationService.getIntervention(interventionId).assetTag();

        SseEmitter emitter = new SseEmitter(properties.streamDeadline().toMillis());
        Runnable cancel = maintenanceClient.trackInterventionStatus(interventionId,
                event -> {
                    try {
                        emitter.send(SseEmitter.event().name("status").data(event));
                        if (event.currentStatus() == InterventionState.COMPLETED
                                || event.currentStatus() == InterventionState.CANCELLED) {
                            equipmentService.releaseFromMaintenance(assetTag);
                        }
                    } catch (IOException | IllegalStateException e) {
                        log.debug("Client SSE déconnecté : {}", e.getMessage());
                    }
                },
                error -> {
                    try {
                        emitter.send(SseEmitter.event().name("error").data(Map.of(
                                "service", error.getService(),
                                "code", error.getRemoteCode(),
                                "message", error.getMessage())));
                    } catch (IOException | IllegalStateException ignored) {
                        // client déjà parti
                    }
                    emitter.complete();
                },
                emitter::complete);

        emitter.onCompletion(cancel);
        emitter.onTimeout(cancel);
        emitter.onError(e -> cancel.run());
        return emitter;
    }
}
