package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentRequest;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentResponse;
import com.assetpilot.asset_service.dto.MaintenanceDtos.CreateMaintenanceRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceTicket;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyCoverage;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyDetails;
import com.assetpilot.asset_service.service.EquipmentWritePrecondition;
import com.assetpilot.asset_service.service.EquipmentService;
import com.assetpilot.asset_service.service.MaintenanceOrchestrationService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/equipments")
@Tag(name = "Equipments", description = "Gestion des équipements du parc informatique")
public class EquipmentController {

    private final EquipmentService equipmentService;
    private final MaintenanceOrchestrationService orchestrationService;

    public EquipmentController(EquipmentService equipmentService, MaintenanceOrchestrationService orchestrationService) {
        this.equipmentService = equipmentService;
        this.orchestrationService = orchestrationService;
    }

    @GetMapping
    @Operation(summary = "Lister les équipements (filtres optionnels : statut, type)")
    public List<EquipmentResponse> list(@RequestParam(required = false) EquipmentStatus status,
                                        @RequestParam(required = false) EquipmentType type) {
        return equipmentService.findAll(status, type).stream().map(EquipmentResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un équipement")
    @ApiResponse(responseCode = "200", description = "Équipement trouvé",
            headers = @Header(name = HttpHeaders.ETAG, description = "ETag fort de cette version",
                    schema = @Schema(type = "string")))
    public ResponseEntity<EquipmentResponse> get(@PathVariable Long id) {
        Equipment equipment = equipmentService.findById(id);
        return ResponseEntity.ok().eTag(EquipmentEtag.value(equipment)).body(EquipmentResponse.from(equipment));
    }

    @PostMapping
    @Operation(summary = "Créer un équipement")
    @ApiResponse(responseCode = "201", description = "Équipement créé",
            headers = @Header(name = HttpHeaders.ETAG, description = "ETag fort de la version créée",
                    schema = @Schema(type = "string")))
    public ResponseEntity<EquipmentResponse> create(@Valid @RequestBody EquipmentRequest request) {
        Equipment created = equipmentService.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}").buildAndExpand(created.getId()).toUri())
                .eTag(EquipmentEtag.value(created))
                .body(EquipmentResponse.from(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour un équipement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipement mis à jour",
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag fort après mise à jour",
                            schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "400", description = "If-Match mal formé ou requête invalide"),
            @ApiResponse(responseCode = "412", description = "Aucun ETag fort ne correspond à la version actuelle"),
            @ApiResponse(responseCode = "428", description = "If-Match obligatoire")
    })
    public ResponseEntity<EquipmentResponse> update(
            @PathVariable Long id,
            @Parameter(name = HttpHeaders.IF_MATCH, in = ParameterIn.HEADER, required = true,
                    description = "ETag fort reçu lors de la lecture. Accepte une liste de tags forts. "
                            + "If-Match: * vérifie seulement l'existence et ne protège pas contre une version ancienne.")
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody EquipmentRequest request) {
        EquipmentWritePrecondition precondition = EquipmentEtag.parseIfMatch(ifMatch);
        Equipment updated = equipmentService.update(id, request, precondition);
        return ResponseEntity.ok().eTag(EquipmentEtag.value(updated)).body(EquipmentResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un équipement (sans historique d'affectation)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Équipement supprimé"),
            @ApiResponse(responseCode = "400", description = "If-Match mal formé"),
            @ApiResponse(responseCode = "412", description = "Aucun ETag fort ne correspond à la version actuelle"),
            @ApiResponse(responseCode = "428", description = "If-Match obligatoire")
    })
    public void delete(
            @PathVariable Long id,
            @Parameter(name = HttpHeaders.IF_MATCH, in = ParameterIn.HEADER, required = true,
                    description = "ETag fort reçu lors de la lecture. Accepte une liste de tags forts. "
                            + "If-Match: * vérifie seulement l'existence et ne protège pas contre une version ancienne.")
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        equipmentService.delete(id, EquipmentEtag.parseIfMatch(ifMatch));
    }

    // ----------------------------------------------------- Flux inter-services

    @GetMapping("/{id}/warranty")
    @Operation(summary = "Vérifier la garantie (Warranty Service — SOAP CheckWarranty)")
    public WarrantyCoverage checkWarranty(@PathVariable Long id) {
        return orchestrationService.checkWarranty(id);
    }

    @GetMapping("/{id}/warranty/details")
    @Operation(summary = "Détails du contrat de garantie (Warranty Service — SOAP GetWarrantyDetails)")
    public WarrantyDetails warrantyDetails(@PathVariable Long id) {
        return orchestrationService.getWarrantyDetails(id);
    }

    @PostMapping("/{id}/maintenance-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Déclarer une panne : vérifie la garantie (SOAP) puis crée/planifie l'intervention (gRPC)")
    public MaintenanceTicket openMaintenance(@PathVariable Long id, @Valid @RequestBody CreateMaintenanceRequest request) {
        return orchestrationService.openMaintenance(id, request);
    }
}
