package com.assetpilot.asset_service.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Enveloppe commune des événements métier échangés sur l'exchange {@code assetpilot.events}.
 * Le {@code type} sert aussi de routing key ; {@code eventId} rend la consommation idempotente.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DomainEvent(
        String eventId,
        String type,
        String source,
        Instant occurredAt,
        Map<String, Object> data
) {

    public static final String SOURCE = "asset-service";

    public DomainEvent {
        data = data == null ? Map.of() : data;
    }

    public static DomainEvent of(String type, Map<String, Object> data) {
        return new DomainEvent(UUID.randomUUID().toString(), type, SOURCE, Instant.now(), data);
    }

    /** Valeur texte d'un champ de {@code data}, ou null si absente ou vide. */
    public String text(String key) {
        Object value = data.get(key);
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }
}
