package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.AssignmentStatus;
import com.assetpilot.asset_service.dto.AssignmentDtos.AssignmentRequest;
import com.assetpilot.asset_service.dto.AssignmentDtos.AssignmentResponse;
import com.assetpilot.asset_service.dto.AssignmentDtos.ReturnAssignmentRequest;
import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.service.AssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/assignments")
@Tag(name = "Assignments", description = "Affectation des équipements aux employés")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping
    @Operation(summary = "Lister les affectations (filtres optionnels : employé, équipement, statut)",
            description = "Sans filtre de statut, les affectations ACTIVE et RETURNED sont incluses. "
                    + "Les filtres employeeId, equipmentId et status présents se combinent avec AND. "
                    + "Les résultats sont triés par id croissant. Aucun résultat, y compris pour un equipmentId "
                    + "inexistant, renvoie 200 avec []. Une affectation supprimée ne figure plus dans l'historique.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des affectations, éventuellement vide",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = AssignmentResponse.class)),
                            examples = @ExampleObject(name = "Aucun résultat", value = "[]"))),
            @ApiResponse(responseCode = "400", description = "Filtre numérique ou statut invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public List<AssignmentResponse> list(@RequestParam(required = false) Long employeeId,
                                         @RequestParam(required = false) Long equipmentId,
                                         @RequestParam(required = false) AssignmentStatus status) {
        return assignmentService.findAll(employeeId, equipmentId, status).stream().map(AssignmentResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une affectation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Affectation trouvée",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = AssignmentResponse.class))),
            @ApiResponse(responseCode = "404", description = "Affectation introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public AssignmentResponse get(@PathVariable Long id) {
        return AssignmentResponse.from(assignmentService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Affecter un équipement disponible à un employé")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Affectation créée",
                    headers = @Header(name = org.springframework.http.HttpHeaders.LOCATION,
                            description = "URI de l'affectation créée",
                            schema = @Schema(type = "string", example = "/api/v1/assignments/5")),
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = AssignmentResponse.class))),
            @ApiResponse(responseCode = "400", description = "Corps JSON ou date invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement ou employé introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Équipement indisponible ou conflit d'intégrité",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public ResponseEntity<AssignmentResponse> create(@Valid @RequestBody AssignmentRequest request) {
        AssignmentResponse created = AssignmentResponse.from(assignmentService.create(request));
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri()).body(created);
    }

    @PatchMapping("/{id}/return")
    @Operation(summary = "Restituer l'équipement (clôture de l'affectation)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Affectation clôturée",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = AssignmentResponse.class))),
            @ApiResponse(responseCode = "400", description = "Date de restitution ou corps invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Affectation introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Affectation déjà clôturée ou date incohérente",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public AssignmentResponse returnEquipment(@PathVariable Long id,
                                              @Valid @RequestBody(required = false) ReturnAssignmentRequest request) {
        return AssignmentResponse.from(assignmentService.returnEquipment(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une affectation clôturée",
            description = "La suppression est autorisée uniquement après restitution. "
                    + "Une affectation supprimée n'est plus consultable.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Affectation supprimée"),
            @ApiResponse(responseCode = "404", description = "Affectation introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Une affectation active ne peut pas être supprimée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public void delete(@PathVariable Long id) {
        assignmentService.delete(id);
    }
}
