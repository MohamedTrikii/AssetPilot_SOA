package com.assetpilot.audit.store;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

/**
 * Chaîne de hachage du journal : {@code hash(n) = SHA-256(champs de n + hash(n-1))}.
 * Modifier, supprimer ou insérer une entrée change son hash, qui ne correspond plus au
 * {@code previous_hash} de l'entrée suivante : la falsification est détectée.
 *
 * <p>Chaque champ est encodé avec sa longueur ({@code 5:hello}) pour qu'un même texte ne puisse
 * pas être découpé autrement entre deux champs.</p>
 */
public final class HashChain {

    /** previous_hash de la toute première entrée. */
    public static final String GENESIS = "0".repeat(64);

    private HashChain() {
    }

    public static String hash(AuditRecord r) {
        StringBuilder canonical = new StringBuilder(256 + r.payload().length());
        field(canonical, Long.toString(r.sequence()));
        field(canonical, r.eventId());
        field(canonical, r.eventType());
        field(canonical, r.source());
        field(canonical, r.actor());
        field(canonical, r.subject());
        field(canonical, r.occurredAt().toString());
        field(canonical, r.recordedAt().toString());
        field(canonical, r.payload());
        field(canonical, r.previousHash());
        return sha256(canonical.toString());
    }

    /** Précision gardée par PostgreSQL (microsecondes) : le hash reste identique après relecture. */
    public static Instant normalize(Instant instant) {
        return instant.truncatedTo(ChronoUnit.MICROS);
    }

    private static void field(StringBuilder sb, String value) {
        if (value == null) {
            sb.append("-1:");
        } else {
            sb.append(value.length()).append(':').append(value);
        }
        sb.append('|');
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
