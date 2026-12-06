package com.assetpilot.audit.store;

import java.time.Instant;

/** Champs d'une entrée couverts par son hash (tout sauf le hash lui-même). */
public record AuditRecord(
        long sequence,
        String eventId,
        String eventType,
        String source,
        String actor,
        String subject,
        Instant occurredAt,
        Instant recordedAt,
        String payload,
        String previousHash
) {
}
