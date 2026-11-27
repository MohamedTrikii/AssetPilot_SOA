package com.assetpilot.maintenance.events;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Enveloppe commune des événements métier publiés sur l'exchange {@code assetpilot.events}.
 * Le {@code type} sert aussi de routing key (ex. {@code maintenance.intervention.completed}).
 * {@code eventId} permet aux consommateurs d'ignorer un message reçu deux fois.
 */
public record DomainEvent(
        String eventId,
        String type,
        String source,
        Instant occurredAt,
        Map<String, Object> data
) {

    public static final String SOURCE = "maintenance-service";

    public static DomainEvent of(String type, Map<String, Object> data) {
        return new DomainEvent(UUID.randomUUID().toString(), type, SOURCE, Instant.now(), data);
    }
}
