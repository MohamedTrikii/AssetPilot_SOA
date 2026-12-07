package com.assetpilot.reporting.rebuild;

import com.assetpilot.audit.grpc.v1.AuditEvent;
import com.assetpilot.audit.grpc.v1.AuditServiceGrpc;
import com.assetpilot.audit.grpc.v1.ReplayEventsRequest;
import com.assetpilot.reporting.TestEvents;
import com.assetpilot.reporting.events.DomainEvent;
import com.assetpilot.reporting.graphql.ReportingQueries;
import com.assetpilot.reporting.projection.EquipmentStats;
import com.assetpilot.reporting.projection.EquipmentStatsRepository;
import com.assetpilot.reporting.projection.Projector;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.protobuf.Timestamp;
import io.grpc.Server;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Démo CQRS : on vide les read models puis on les reconstruit en rejouant le journal d'audit ;
 * le tableau de bord obtenu est identique à celui construit au fil de l'eau. PostgreSQL réel
 * (Testcontainers) ; le journal d'audit est un serveur gRPC en mémoire qui rejoue les mêmes
 * événements. Ignoré si Docker est absent.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "grpc.client.audit.address=in-process:fake-audit")
class RebuildIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static final List<DomainEvent> JOURNAL = TestEvents.scenario(LocalDate.now(ZoneId.of("Africa/Tunis")));
    static Server fakeAudit;

    @BeforeAll
    static void startFakeAudit() throws Exception {
        ObjectMapper json = new ObjectMapper();
        fakeAudit = InProcessServerBuilder.forName("fake-audit").directExecutor()
                .addService(new AuditServiceGrpc.AuditServiceImplBase() {
                    @Override
                    public void replayEvents(ReplayEventsRequest request, StreamObserver<AuditEvent> out) {
                        long seq = 1;
                        for (DomainEvent e : JOURNAL) {
                            try {
                                out.onNext(AuditEvent.newBuilder()
                                        .setSequence(seq++).setEventId(e.eventId()).setType(e.type()).setSource(e.source())
                                        .setOccurredAt(Timestamp.newBuilder().setSeconds(e.occurredAt().getEpochSecond())
                                                .setNanos(e.occurredAt().getNano()))
                                        .setPayloadJson(json.writeValueAsString(e.data()))
                                        .build());
                            } catch (Exception ex) {
                                out.onError(ex);
                                return;
                            }
                        }
                        out.onCompleted();
                    }
                })
                .build().start();
    }

    @AfterAll
    static void stopFakeAudit() {
        fakeAudit.shutdownNow();
    }

    @Autowired
    Projector projector;

    @Autowired
    ProjectionRebuilder rebuilder;

    @Autowired
    ReportingQueries queries;

    @Autowired
    EquipmentStatsRepository equipments;

    private record Snapshot(List<String> equipments, ReportingQueries.InterventionKpi kpi,
                            List<ReportingQueries.WarrantyView> warranties, List<ReportingQueries.LicenseView> licenses) {
    }

    private Snapshot snapshot() {
        List<String> rows = new ArrayList<>();
        for (EquipmentStats e : queries.equipments(100, ReportingQueries.EquipmentOrder.ASSET_ID)) {
            rows.add(String.join("|", e.getAssetId(), String.valueOf(e.getName()), String.valueOf(e.getHolderEmployeeId()),
                    String.valueOf(e.getAssignmentCount()), String.valueOf(e.getFailureCount()),
                    String.valueOf(e.getCompletedInterventions()), String.valueOf(e.getLastActivityAt())));
        }
        return new Snapshot(rows, queries.interventionKpi(), queries.expiringWarranties(30), queries.licenseUsage());
    }

    @Test
    void emptiedReadModelsAreRebuiltIdenticallyFromTheAuditJournal() {
        projector.clearAll();
        JOURNAL.forEach(projector::apply);
        Snapshot live = snapshot();
        assertThat(live.equipments()).hasSize(2);

        projector.clearAll();
        assertThat(equipments.count()).isZero();

        ProjectionRebuilder.RebuildResult result = rebuilder.rebuild();
        assertThat(result.replayedEvents()).isEqualTo(JOURNAL.size());
        assertThat(result.projectedEvents()).isEqualTo(JOURNAL.size());

        assertThat(snapshot()).isEqualTo(live);
        assertThat(queries.projectionStatus().getLastRebuildEvents()).isEqualTo(JOURNAL.size());

        // Rejouer encore une fois sans vider : rien n'est compté deux fois
        rebuilder.rebuild();
        assertThat(snapshot()).isEqualTo(live);
    }
}
