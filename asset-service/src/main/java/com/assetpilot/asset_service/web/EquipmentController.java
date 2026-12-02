package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentRequest;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentResponse;
import com.assetpilot.asset_service.dto.EquipmentDtos.WarrantyRegistrationRequest;
import com.assetpilot.asset_service.dto.EquipmentRecommendationDtos.RecommendationsResponse;
import com.assetpilot.asset_service.dto.MaintenanceDtos.CreateMaintenanceRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.ExpiringWarrantyItem;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceTicket;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyCoverage;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyDetails;
import com.assetpilot.asset_service.service.EquipmentRecommendationService;
import com.assetpilot.asset_service.service.EquipmentWritePrecondition;
import com.assetpilot.asset_service.service.EquipmentService;
import com.assetpilot.asset_service.service.MaintenanceOrchestrationService;
import com.assetpilot.asset_service.service.WarrantyExpiryAlertService;
import com.assetpilot.asset_service.service.EmployeePortalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import org.springframework.validation.annotation.Validated;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/equipments")
@Tag(name = "Equipments", description = "Gestion des équipements du parc informatique")
@Validated
public class EquipmentController {

    static final String TOTAL_COUNT = "X-Total-Count";
    static final String TOTAL_PAGES = "X-Total-Pages";
    static final int DEFAULT_PAGE_SIZE = 20;
    private static final String SORT_PATTERN = "^(id|assetTag|name|type|status|purchaseDate),(asc|desc)$";

    private final EquipmentService equipmentService;
    private final MaintenanceOrchestrationService orchestrationService;
    private final EquipmentRecommendationService recommendationService;
    private final WarrantyExpiryAlertService warrantyAlertService;
    private final EmployeePortalService portalService;

    public EquipmentController(EquipmentService equipmentService, MaintenanceOrchestrationService orchestrationService,
                               EquipmentRecommendationService recommendationService,
                               WarrantyExpiryAlertService warrantyAlertService, EmployeePortalService portalService) {
        this.equipmentService = equipmentService;
        this.orchestrationService = orchestrationService;
        this.recommendationService = recommendationService;
        this.warrantyAlertService = warrantyAlertService;
        this.portalService = portalService;
    }

    @GetMapping
    @Operation(summary = "Lister les équipements (filtres, recherche, tri et pagination optionnels)",
            description = "Sans `page` ni `size`, renvoie toute la liste (comportement historique). "
                    + "Avec `page` et/ou `size`, renvoie seulement la page demandée. Dans les deux cas, "
                    + "les en-têtes `X-Total-Count` et `X-Total-Pages` donnent le nombre total d'équipements "
                    + "correspondant aux filtres et le nombre de pages.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipements de la page demandée",
                    headers = {
                            @Header(name = TOTAL_COUNT, description = "Nombre total d'équipements correspondant aux filtres",
                                    schema = @Schema(type = "integer", example = "42")),
                            @Header(name = TOTAL_PAGES, description = "Nombre de pages pour la taille demandée",
                                    schema = @Schema(type = "integer", example = "3"))
                    },
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = EquipmentResponse.class)))),
            @ApiResponse(responseCode = "400", description = "Filtre, tri ou pagination invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public ResponseEntity<List<EquipmentResponse>> list(
            @RequestParam(required = false) EquipmentStatus status,
            @RequestParam(required = false) EquipmentType type,
            @Parameter(description = "Recherche insensible à la casse dans l'étiquette, le nom, le numéro de série, "
                    + "la marque et le modèle", example = "dell")
            @RequestParam(required = false) @Size(max = 100) String q,
            @Parameter(description = "Numéro de page, à partir de 0", example = "0")
            @RequestParam(required = false) @Min(0) Integer page,
            @Parameter(description = "Taille de page, de 1 à 100 (20 si seul `page` est fourni)", example = "20")
            @RequestParam(required = false) @Min(1) @Max(100) Integer size,
            @Parameter(description = "Tri `champ,sens` ; champs : id, assetTag, name, type, status, purchaseDate ; "
                    + "sens : asc ou desc", example = "assetTag,asc")
            @RequestParam(defaultValue = "id,asc") @Pattern(regexp = SORT_PATTERN,
                    message = "tri attendu : champ,asc|desc avec champ parmi id, assetTag, name, type, status, purchaseDate")
            String sort) {
        String[] parts = sort.split(",");
        Sort order = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
        if (!"id".equals(parts[0])) order = order.and(Sort.by("id")); // ordre stable entre deux pages
        Pageable pageable = page == null && size == null
                ? Pageable.unpaged(order)
                : PageRequest.of(page == null ? 0 : page, size == null ? DEFAULT_PAGE_SIZE : size, order);

        Page<Equipment> result = equipmentService.search(status, type, q, pageable);
        return ResponseEntity.ok()
                .header(TOTAL_COUNT, String.valueOf(result.getTotalElements()))
                .header(TOTAL_PAGES, String.valueOf(result.getTotalPages()))
                .body(result.map(EquipmentResponse::from).getContent());
    }

    @GetMapping("/recommendations")
    @Operation(summary = "Recommander des équipements disponibles",
            description = "Lecture seule : filtre les équipements AVAILABLE du type demandé et les classe "
                    + "par date d'achat connue croissante, dates absentes en dernier, puis id croissant. "
                    + "Ce classement favorise la rotation des équipements les plus anciens; il ne mesure "
                    + "ni leur qualité ni leur usure. Une recommandation ne réserve pas l'équipement; "
                    + "l'affectation vérifie à nouveau sa disponibilité. Aucun candidat renvoie une liste vide.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recommandations classées, éventuellement vides",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = RecommendationsResponse.class),
                            examples = @ExampleObject(name = "Aucun candidat",
                                    value = "{\"requestedType\":\"LAPTOP\",\"limit\":5,\"recommendations\":[]}"))),
            @ApiResponse(responseCode = "400", description = "Type absent ou invalide, limite invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public RecommendationsResponse recommend(
            @Parameter(name = "type", description = "Type d'équipement obligatoire", required = true, example = "LAPTOP")
            @RequestParam EquipmentType type,
            @Parameter(name = "limit", description = "Nombre maximal de recommandations (défaut 10, de 1 à 50)",
                    example = "5")
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return recommendationService.recommend(type, limit);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un équipement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipement trouvé",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = EquipmentResponse.class)),
            headers = @Header(name = HttpHeaders.ETAG, description = "ETag fort de cette version",
                    schema = @Schema(type = "string", example = "\"equipment-42-v3\""))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public ResponseEntity<EquipmentResponse> get(@PathVariable Long id) {
        Equipment equipment = equipmentService.findById(id);
        return ResponseEntity.ok().eTag(EquipmentEtag.value(equipment)).body(EquipmentResponse.from(equipment));
    }

    @PostMapping
    @Operation(summary = "Créer un équipement (avec enregistrement optionnel de garantie)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Équipement créé",
                    headers = {
                            @Header(name = HttpHeaders.LOCATION, description = "URI de l'équipement créé",
                                    schema = @Schema(type = "string", example = "/api/v1/equipments/42")),
                            @Header(name = HttpHeaders.ETAG, description = "ETag fort de la version créée",
                                    schema = @Schema(type = "string", example = "\"equipment-42-v0\""))
                    },
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = EquipmentResponse.class))),
            @ApiResponse(responseCode = "400", description = "Corps JSON ou champs invalides",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Règle métier ou contrainte d'intégrité non respectée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public ResponseEntity<EquipmentResponse> create(@Valid @RequestBody EquipmentRequest request) {
        Equipment created = equipmentService.create(request);
        WarrantyCoverage warranty = null;
        if (request.warranty() != null) {
            warranty = orchestrationService.registerWarranty(created.getAssetTag(), request.warranty());
        }
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}").buildAndExpand(created.getId()).toUri())
                .eTag(EquipmentEtag.value(created))
                .body(EquipmentResponse.from(created, warranty));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour un équipement",
            description = "If-Match est obligatoire. Exemple : If-Match: \"equipment-42-v3\". "
                    + "Les listes de tags forts sont acceptées. If-Match: * vérifie seulement l'existence "
                    + "et ne protège pas contre une version ancienne.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipement mis à jour",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = EquipmentResponse.class)),
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag fort après mise à jour",
                            schema = @Schema(type = "string", example = "\"equipment-42-v4\""))),
            @ApiResponse(responseCode = "400", description = "If-Match mal formé ou corps invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Règle métier, intégrité ou conflit concurrent non conditionnel",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "412", description = "Aucun ETag fort ne correspond à la version actuelle",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "428", description = "If-Match obligatoire",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public ResponseEntity<EquipmentResponse> update(
            @PathVariable Long id,
            @Parameter(name = HttpHeaders.IF_MATCH, in = ParameterIn.HEADER, required = true,
                    description = "ETag fort reçu lors de la lecture. Accepte une liste de tags forts. "
                            + "If-Match: * vérifie seulement l'existence et ne protège pas contre une version ancienne.",
                    example = "\"equipment-42-v3\"")
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody EquipmentRequest request) {
        EquipmentWritePrecondition precondition = EquipmentEtag.parseIfMatch(ifMatch);
        Equipment updated = equipmentService.update(id, request, precondition);
        return ResponseEntity.ok().eTag(EquipmentEtag.value(updated)).body(EquipmentResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un équipement (sans historique d'affectation)",
            description = "If-Match est obligatoire. Exemple : If-Match: \"equipment-42-v3\". "
                    + "Les listes de tags forts sont acceptées. If-Match: * vérifie seulement l'existence "
                    + "et ne protège pas contre une version ancienne.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Équipement supprimé"),
            @ApiResponse(responseCode = "400", description = "If-Match mal formé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Équipement protégé par des règles métier",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "412", description = "Aucun ETag fort ne correspond à la version actuelle",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "428", description = "If-Match obligatoire",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public void delete(
            @PathVariable Long id,
            @Parameter(name = HttpHeaders.IF_MATCH, in = ParameterIn.HEADER, required = true,
                    description = "ETag fort reçu lors de la lecture. Accepte une liste de tags forts. "
                            + "If-Match: * vérifie seulement l'existence et ne protège pas contre une version ancienne.",
                    example = "\"equipment-42-v3\"")
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        equipmentService.delete(id, EquipmentEtag.parseIfMatch(ifMatch));
    }

    // ----------------------------------------------------- Flux inter-services

    // ------------------------------------------------------------------ US-121
    @GetMapping("/warranty-expiring")
    @Operation(
            summary = "Lister les garanties expirées ou expirant bientôt (Warranty Service — SOAP ListExpiringWarranties)",
            description = "Inclut toutes les garanties déjà expirées et celles dont l'expiration survient dans la fenêtre `days`. "
                        + "Enrichit chaque résultat avec le nom et le type de l'équipement.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des garanties expirées et de celles arrivant à expiration dans la fenêtre",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = ExpiringWarrantyItem.class)))),
            @ApiResponse(responseCode = "400", description = "days hors de [1, 365]",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse SOAP invalide ou faute distante",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Warranty Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai SOAP dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public List<ExpiringWarrantyItem> listWarrantyExpiring(
            @Parameter(description = "Fenêtre en jours (1–365)", in = ParameterIn.QUERY, example = "30")
            @RequestParam(defaultValue = "30") @Min(1) @Max(365) int days) {
        return orchestrationService.listExpiringWarranties(days);
    }

    // ------------------------------------------------------------------ US-072
    @PostMapping("/warranty-expiring/alerts")
    @Operation(
            summary = "Envoyer maintenant les alertes d'expiration de garantie (US-072)",
            description = "Lance la tâche planifiée quotidienne : chaque garantie ACTIVE qui expire dans la fenêtre "
                        + "configurée (30 jours par défaut) produit un événement asset.warranty.expiring, une seule fois "
                        + "par garantie et par date de fin. Le service IT est prévenu dans l'application et par email.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Garanties signalées par cet appel (vide si déjà toutes signalées)",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = ExpiringWarrantyItem.class)))),
            @ApiResponse(responseCode = "503", description = "Warranty Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public List<ExpiringWarrantyItem> sendWarrantyExpiryAlerts() {
        return warrantyAlertService.sendAlerts();
    }

    @GetMapping("/{id}/warranty")
    @Operation(summary = "Vérifier la garantie (Warranty Service — SOAP CheckWarranty)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Résultat de la vérification SOAP",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = WarrantyCoverage.class))),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse SOAP invalide ou faute distante",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Warranty Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai SOAP dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public WarrantyCoverage checkWarranty(@PathVariable Long id) {
        return orchestrationService.checkWarranty(id);
    }

    @PostMapping("/{id}/warranty")
    @Operation(summary = "Renouveler la garantie d'un équipement (Warranty Service — SOAP RegisterWarranty)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Garantie renouvelée avec succès",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = WarrantyCoverage.class))),
            @ApiResponse(responseCode = "400", description = "Corps de requête invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse SOAP invalide ou faute distante",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Warranty Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai SOAP dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public WarrantyCoverage renewWarranty(@PathVariable Long id, @Valid @RequestBody WarrantyRegistrationRequest request) {
        return orchestrationService.renewWarranty(id, request);
    }

    @PostMapping("/warranty-renew")
    @Operation(summary = "Renouveler la garantie via assetTag")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Garantie renouvelée avec succès",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = WarrantyCoverage.class))),
            @ApiResponse(responseCode = "400", description = "Corps ou paramètre invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public WarrantyCoverage renewWarrantyByAssetTag(
            @RequestParam String assetTag,
            @Valid @RequestBody WarrantyRegistrationRequest request) {
        return orchestrationService.renewWarrantyByAssetTag(assetTag, request);
    }

    @GetMapping("/{id}/warranty/details")
    @Operation(summary = "Détails du contrat de garantie (Warranty Service — SOAP GetWarrantyDetails)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détails du contrat SOAP",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = WarrantyDetails.class))),
            @ApiResponse(responseCode = "400", description = "Identifiant invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement ou contrat introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Réponse SOAP invalide ou faute distante",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Warranty Service indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai SOAP dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public WarrantyDetails warrantyDetails(@PathVariable Long id) {
        return orchestrationService.getWarrantyDetails(id);
    }

    @PostMapping("/{id}/maintenance-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Déclarer une panne : vérifie la garantie (SOAP) puis crée/planifie l'intervention (gRPC)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Demande créée et intervention éventuellement planifiée",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = MaintenanceTicket.class))),
            @ApiResponse(responseCode = "400", description = "Corps invalide ou date de planification non future",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Équipement introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Règle métier non respectée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "502", description = "Erreur de protocole du service distant",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "503", description = "Service distant indisponible",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "504", description = "Délai d'appel distant dépassé",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public MaintenanceTicket openMaintenance(
            @Parameter(hidden = true) @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @Parameter(hidden = true) @RequestHeader(value = "X-Employee-Id", required = false) String employeeId,
            @PathVariable Long id, @Valid @RequestBody CreateMaintenanceRequest request) {
        // Service IT, ou sécurité désactivée : toute panne ; employé : seulement sur ses équipements (US-070)
        boolean itStaff = roles == null || java.util.Arrays.stream(roles.split(",")).map(String::trim)
                .anyMatch(r -> r.equals("IT_AGENT") || r.equals("ADMIN"));
        if (itStaff) {
            return orchestrationService.openMaintenance(id, request);
        }
        return portalService.declareBreakdown(EmployeePortalController.currentEmployee(roles, employeeId, null), id,
                request);
    }
}
