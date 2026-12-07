package com.assetpilot.audit.store;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class HashChainTest {

    private static final Instant AT = Instant.parse("2026-12-01T10:15:30.123456Z");

    private static AuditRecord record(String payload, String actor) {
        return new AuditRecord(1, "evt-1", "asset.equipment.assigned", "asset-service", actor, "PC-1",
                AT, AT, payload, HashChain.GENESIS);
    }

    @Test
    void sameContentGivesSameSha256() {
        String hash = HashChain.hash(record("{\"a\":1}", "alice"));
        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(HashChain.hash(record("{\"a\":1}", "alice"))).isEqualTo(hash);
    }

    @Test
    void anyChangeChangesTheHash() {
        String original = HashChain.hash(record("{\"a\":1}", "alice"));
        assertThat(HashChain.hash(record("{\"a\":2}", "alice"))).isNotEqualTo(original);
        assertThat(HashChain.hash(record("{\"a\":1}", "bob"))).isNotEqualTo(original);
        assertThat(HashChain.hash(record("{\"a\":1}", null))).isNotEqualTo(original);
    }

    @Test
    void fieldBoundariesCannotBeShifted() {
        AuditRecord a = new AuditRecord(1, "ab", "c", "s", null, null, AT, AT, "{}", HashChain.GENESIS);
        AuditRecord b = new AuditRecord(1, "a", "bc", "s", null, null, AT, AT, "{}", HashChain.GENESIS);
        assertThat(HashChain.hash(a)).isNotEqualTo(HashChain.hash(b));
    }

    @Test
    void normalizeKeepsMicroseconds() {
        assertThat(HashChain.normalize(Instant.parse("2026-12-01T10:15:30.123456789Z")))
                .isEqualTo(AT);
    }
}
