package com.assetpilot.asset_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

@Schema(name = "ProblemDetailResponse", description = "Erreur HTTP au format application/problem+json")
public record ApiProblemResponse(
        @Schema(description = "URI du type de problème", example = "about:blank")
        String type,
        @Schema(description = "Titre court", example = "Règle métier non respectée")
        String title,
        @Schema(description = "Code HTTP")
        Integer status,
        @Schema(description = "Explication lisible de l'erreur", example = "L'équipement est déjà affecté")
        String detail,
        @Schema(description = "URI de la requête concernée (peut être absente)",
                example = "/api/v1/equipments/42", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String instance,
        @Schema(description = "Date et heure de création de l'erreur", format = "date-time",
                example = "2026-11-25T00:00:00Z")
        Instant timestamp,
        @Schema(description = "Présent pour les erreurs de validation",
                example = "{\"email\":\"doit être une adresse valide\"}",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        Map<String, String> errors,
        @Schema(description = "Présent pour les erreurs d'un service distant", example = "Maintenance Service",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String service,
        @Schema(description = "Code d'erreur renvoyé par le service distant", example = "UNAVAILABLE",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String remoteCode
) {
}
