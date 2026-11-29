package com.assetpilot.asset_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Messagerie employé ↔ service IT attachée aux interventions (US-069). */
public final class MessageDtos {

    private MessageDtos() {
    }

    @Schema(name = "InterventionMessage", description = "Message du fil d'une intervention")
    public record MessageView(
            String id,
            String interventionId,
            @Schema(description = "assetTag de l'équipement concerné", example = "AST-001")
            String assetId,
            @Schema(description = "Auteur : it-service ou employee:<id>", example = "employee:1")
            String author,
            @Schema(example = "Amine Gharbi")
            String authorName,
            @Schema(example = "L'écran clignote toujours après le redémarrage.")
            String body,
            Instant createdAt,
            @Schema(description = "Vrai si le message a été écrit par l'utilisateur courant")
            boolean mine
    ) {
    }

    @Schema(name = "PostMessageRequest")
    public record PostMessageRequest(
            @NotBlank(message = "Le message est obligatoire")
            @Size(max = 2000, message = "Le message ne doit pas dépasser 2000 caractères")
            String body
    ) {
    }
}
