package com.assetpilot.notification.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.Map;

/**
 * Enveloppe commune des événements métier reçus de l'exchange {@code assetpilot.events}
 * (publiés par le Maintenance Service et l'Asset Service).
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

    /** Valeur entière d'un champ de {@code data}, ou null si absente ou invalide. */
    public Long number(String key) {
        Object value = data.get(key);
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return value == null ? null : Long.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
