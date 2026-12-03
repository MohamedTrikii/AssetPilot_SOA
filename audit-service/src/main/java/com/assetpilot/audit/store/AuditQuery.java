package com.assetpilot.audit.store;

import java.time.Instant;

/** Filtres de recherche dans le journal ; un champ null ou vide n'est pas appliqué. */
public record AuditQuery(String typePrefix, String source, String actor, String subject,
                         Instant from, Instant to) {
}
