package com.assetpilot.audit.store;

import com.assetpilot.audit.events.DomainEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.assetpilot.audit.TestEvents.equipmentAssigned;
import static com.assetpilot.audit.TestEvents.interventionCompleted;
import static com.assetpilot.audit.TestEvents.newAssetId;
import static com.assetpilot.audit.TestEvents.requestCreated;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Event Store sur H2 : chaînage, idempotence, ajout seul et détection de falsification. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:audit-ledger-test;DB_CLOSE_DELAY=-1",
        "grpc.server.port=-1",
        "grpc.server.in-process-name=audit-ledger-test",
        "server.port=0"
})
class AuditLedgerTest {

    @Autowired
    AuditLedger ledger;

    @Autowired
    AuditEventRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    /** Vide le journal et remet les deux triggers « ajout seul » (certains tests les retirent). */
    private void reset() {
        jdbc.execute("DROP TRIGGER IF EXISTS audit_events_no_update");
        jdbc.execute("DROP TRIGGER IF EXISTS audit_events_no_delete");
        jdbc.execute("DELETE FROM audit_events");
        jdbc.execute("CREATE TRIGGER audit_events_no_update BEFORE UPDATE ON audit_events "
                + "FOR EACH ROW CALL 'com.assetpilot.audit.store.AppendOnlyH2Trigger'");
        jdbc.execute("CREATE TRIGGER audit_events_no_delete BEFORE DELETE ON audit_events "
                + "FOR EACH ROW CALL 'com.assetpilot.audit.store.AppendOnlyH2Trigger'");
    }

    @Test
    void entriesAreChainedBySha256() {
        reset();
        String asset = newAssetId();
        ledger.append(requestCreated(asset, "employee-12"));
        ledger.append(equipmentAssigned(asset, 12));
        ledger.append(interventionCompleted(asset));

        List<AuditEventEntity> all = repository.findAll(org.springframework.data.domain.Sort.by("sequence"));
        assertThat(all).extracting(AuditEventEntity::getSequence).containsExactly(1L, 2L, 3L);
        assertThat(all.get(0).getPreviousHash()).isEqualTo(HashChain.GENESIS);
        assertThat(all.get(1).getPreviousHash()).isEqualTo(all.get(0).getHash());
        assertThat(all.get(2).getPreviousHash()).isEqualTo(all.get(1).getHash());
        assertThat(all.get(0).getActor()).isEqualTo("employee-12");
        assertThat(all.get(1).getActor()).isEqualTo("12");
        assertThat(all).allSatisfy(e -> assertThat(e.getSubject()).isEqualTo(asset));

        ChainVerification v = ledger.verifyChain();
        assertThat(v.valid()).isTrue();
        assertThat(v.checkedCount()).isEqualTo(3);
        assertThat(v.headHash()).isEqualTo(all.get(2).getHash());
    }

    @Test
    void sameEventIdIsJournaledOnlyOnce() {
        reset();
        DomainEvent event = requestCreated(newAssetId(), "employee-1");
        assertThat(ledger.append(event)).isTrue();
        assertThat(ledger.append(event)).isFalse();
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void incompleteEnvelopeIsRejected() {
        DomainEvent noId = new DomainEvent(null, "asset.x", "asset-service", Instant.now(), Map.of());
        assertThatThrownBy(() -> ledger.append(noId)).isInstanceOf(InvalidAuditEventException.class);
    }

    @Test
    void databaseRefusesUpdateAndDelete() {
        reset();
        ledger.append(requestCreated(newAssetId(), "employee-1"));
        assertThatThrownBy(() -> jdbc.update("UPDATE audit_events SET actor = 'mallory'"))
                .rootCause().hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_events"))
                .rootCause().hasMessageContaining("ajout seul");
        assertThat(ledger.verifyChain().valid()).isTrue();
    }

    @Test
    void tamperedEntryIsDetected() {
        reset();
        String asset = newAssetId();
        for (int i = 0; i < 4; i++) {
            ledger.append(equipmentAssigned(asset, i));
        }
        // Attaquant avec accès direct à la base : il retire le trigger puis réécrit l'entrée 2
        jdbc.execute("DROP TRIGGER audit_events_no_update");
        jdbc.update("UPDATE audit_events SET payload = '{\"assetId\":\"autre\"}' WHERE sequence = 2");

        ChainVerification v = ledger.verifyChain();
        assertThat(v.valid()).isFalse();
        assertThat(v.firstInvalidSequence()).isEqualTo(2);
        assertThat(v.checkedCount()).isEqualTo(1);
        assertThat(v.reason()).contains("modifié");
    }

    @Test
    void recomputedHashStillBreaksTheNextLink() {
        reset();
        for (int i = 0; i < 3; i++) {
            ledger.append(equipmentAssigned(newAssetId(), i));
        }
        // L'attaquant recalcule même le hash de l'entrée modifiée : c'est l'entrée suivante qui casse
        AuditEventEntity second = repository.findById(2L).orElseThrow();
        AuditRecord forged = new AuditRecord(2, second.getEventId(), second.getEventType(), second.getSource(),
                "mallory", second.getSubject(), second.getOccurredAt(), second.getRecordedAt(),
                second.getPayload(), second.getPreviousHash());
        jdbc.execute("DROP TRIGGER audit_events_no_update");
        jdbc.update("UPDATE audit_events SET actor = 'mallory', hash = ? WHERE sequence = 2", HashChain.hash(forged));

        ChainVerification v = ledger.verifyChain();
        assertThat(v.valid()).isFalse();
        assertThat(v.firstInvalidSequence()).isEqualTo(3);
    }

    @Test
    void deletedEntryIsDetected() {
        reset();
        for (int i = 0; i < 3; i++) {
            ledger.append(equipmentAssigned(newAssetId(), i));
        }
        jdbc.execute("DROP TRIGGER audit_events_no_delete");
        jdbc.update("DELETE FROM audit_events WHERE sequence = 2");

        ChainVerification v = ledger.verifyChain();
        assertThat(v.valid()).isFalse();
        assertThat(v.firstInvalidSequence()).isEqualTo(2);
        assertThat(v.reason()).contains("manquante");
    }

    @Test
    void replayStreamsInChainOrderFromAPosition() {
        reset();
        String asset = newAssetId();
        ledger.append(requestCreated(asset, "e1"));
        ledger.append(equipmentAssigned(asset, 1));
        ledger.append(interventionCompleted(asset));

        List<Long> seen = new ArrayList<>();
        long sent = ledger.replay(2, List.of(), () -> true, e -> seen.add(e.getSequence()));
        assertThat(sent).isEqualTo(2);
        assertThat(seen).containsExactly(2L, 3L);

        List<String> maintenanceOnly = new ArrayList<>();
        ledger.replay(0, List.of("maintenance."), () -> true, e -> maintenanceOnly.add(e.getEventType()));
        assertThat(maintenanceOnly).containsExactly("maintenance.request.created", "maintenance.intervention.completed");
    }
}
