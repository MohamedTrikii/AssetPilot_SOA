package com.assetpilot.audit.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.Map;

/**
 * Enveloppe commune des événements métier publiés sur l'exchange {@code assetpilot.events}
 * (Asset, Maintenance et, plus tard, License).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DomainEvent(
        String eventId,
        String type,
        String source,
        Instant occurredAt,
        Map<String, Object> data
) {

    public DomainEvent {
        data = data == null ? Map.of() : data;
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
