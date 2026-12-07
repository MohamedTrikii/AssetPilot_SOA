package com.assetpilot.audit.grpc;

import com.assetpilot.audit.grpc.v1.AuditEvent;
import com.assetpilot.audit.grpc.v1.AuditServiceGrpc;
import com.assetpilot.audit.grpc.v1.QueryAuditTrailRequest;
import com.assetpilot.audit.grpc.v1.QueryAuditTrailResponse;
import com.assetpilot.audit.grpc.v1.ReplayEventsRequest;
import com.assetpilot.audit.grpc.v1.VerifyChainRequest;
import com.assetpilot.audit.grpc.v1.VerifyChainResponse;
import com.assetpilot.audit.store.AuditLedger;
import com.assetpilot.audit.store.HashChain;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.assetpilot.audit.TestEvents.equipmentAssigned;
import static com.assetpilot.audit.TestEvents.interventionCompleted;
import static com.assetpilot.audit.TestEvents.newAssetId;
import static com.assetpilot.audit.TestEvents.requestCreated;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Contrat gRPC complet sur un serveur en mémoire. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:audit-grpc-test;DB_CLOSE_DELAY=-1",
        "grpc.server.port=-1",
        "grpc.server.in-process-name=audit-grpc-test",
        "server.port=0"
})
class AuditGrpcIntegrationTest {

    @Autowired
    AuditLedger ledger;

    private ManagedChannel channel;
    private AuditServiceGrpc.AuditServiceBlockingStub stub;

    @BeforeEach
    void setUp() {
        channel = InProcessChannelBuilder.forName("audit-grpc-test").build();
        stub = AuditServiceGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() {
        channel.shutdownNow();
    }

    @Test
    void queryReplayAndVerifyOverGrpc() {
        String asset = newAssetId();
        ledger.append(requestCreated(asset, "employee-7"));
        ledger.append(equipmentAssigned(asset, 7));
        ledger.append(interventionCompleted(asset));
        ledger.append(equipmentAssigned(newAssetId(), 8));

        QueryAuditTrailResponse bySubject = stub.queryAuditTrail(QueryAuditTrailRequest.newBuilder()
                .setSubject(asset).build());
        assertThat(bySubject.getTotalCount()).isEqualTo(3);
        assertThat(bySubject.getEventsList()).extracting(AuditEvent::getType).containsExactly(
                "maintenance.request.created", "asset.equipment.assigned", "maintenance.intervention.completed");
        assertThat(bySubject.getEvents(0).getActor()).isEqualTo("employee-7");

        QueryAuditTrailResponse maintenance = stub.queryAuditTrail(QueryAuditTrailRequest.newBuilder()
                .setSubject(asset).setTypePrefix("maintenance.").setPageSize(1).build());
        assertThat(maintenance.getTotalCount()).isEqualTo(2);
        assertThat(maintenance.getEventsList()).hasSize(1);

        // Server streaming : toute la chaîne, dans l'ordre, chaque maillon pointant vers le précédent
        List<AuditEvent> replayed = new ArrayList<>();
        Iterator<AuditEvent> it = stub.replayEvents(ReplayEventsRequest.newBuilder().setFromSequence(0).build());
        it.forEachRemaining(replayed::add);
        assertThat(replayed).hasSizeGreaterThanOrEqualTo(4);
        assertThat(replayed.get(0).getPreviousHash()).isEqualTo(HashChain.GENESIS);
        for (int i = 1; i < replayed.size(); i++) {
            assertThat(replayed.get(i).getSequence()).isEqualTo(replayed.get(i - 1).getSequence() + 1);
            assertThat(replayed.get(i).getPreviousHash()).isEqualTo(replayed.get(i - 1).getHash());
        }

        long last = replayed.get(replayed.size() - 1).getSequence();
        List<AuditEvent> tail = new ArrayList<>();
        stub.replayEvents(ReplayEventsRequest.newBuilder().setFromSequence(last).build()).forEachRemaining(tail::add);
        assertThat(tail).extracting(AuditEvent::getSequence).containsExactly(last);

        VerifyChainResponse verify = stub.verifyChain(VerifyChainRequest.getDefaultInstance());
        assertThat(verify.getValid()).isTrue();
        assertThat(verify.getCheckedCount()).isEqualTo(replayed.size());
        assertThat(verify.getHeadHash()).isEqualTo(replayed.get(replayed.size() - 1).getHash());
    }

    @Test
    void invalidPagingIsRejected() {
        assertThatThrownBy(() -> stub.queryAuditTrail(QueryAuditTrailRequest.newBuilder().setPageSize(500).build()))
                .isInstanceOf(StatusRuntimeException.class)
                .extracting(e -> ((StatusRuntimeException) e).getStatus().getCode())
                .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }
}
