package com.assetpilot.audit.grpc;

import com.assetpilot.audit.grpc.v1.AuditEvent;
import com.assetpilot.audit.grpc.v1.AuditServiceGrpc;
import com.assetpilot.audit.grpc.v1.QueryAuditTrailRequest;
import com.assetpilot.audit.grpc.v1.QueryAuditTrailResponse;
import com.assetpilot.audit.grpc.v1.ReplayEventsRequest;
import com.assetpilot.audit.grpc.v1.VerifyChainRequest;
import com.assetpilot.audit.grpc.v1.VerifyChainResponse;
import com.assetpilot.audit.store.AuditEventEntity;
import com.assetpilot.audit.store.AuditLedger;
import com.assetpilot.audit.store.AuditQuery;
import com.assetpilot.audit.store.ChainVerification;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;

import java.time.Instant;

/** Service gRPC du journal d'audit (contrat : assetpilot/audit/v1/audit.proto). */
@GrpcService
public class AuditGrpcService extends AuditServiceGrpc.AuditServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(AuditGrpcService.class);
    static final int DEFAULT_PAGE_SIZE = 50;
    static final int MAX_PAGE_SIZE = 200;

    private final AuditLedger ledger;

    public AuditGrpcService(AuditLedger ledger) {
        this.ledger = ledger;
    }

    @Override
    public void queryAuditTrail(QueryAuditTrailRequest request, StreamObserver<QueryAuditTrailResponse> responseObserver) {
        int page = request.getPage();
        int size = request.getPageSize() == 0 ? DEFAULT_PAGE_SIZE : request.getPageSize();
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("page >= 0 et page_size entre 1 et " + MAX_PAGE_SIZE + " sont attendus")
                    .asRuntimeException());
            return;
        }
        Instant from = request.hasFrom() ? ProtoMapper.instant(request.getFrom()) : null;
        Instant to = request.hasTo() ? ProtoMapper.instant(request.getTo()) : null;
        if (from != null && to != null && !from.isBefore(to)) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription("'from' doit précéder 'to'").asRuntimeException());
            return;
        }

        Page<AuditEventEntity> result = ledger.query(new AuditQuery(request.getTypePrefix(), request.getSource(),
                request.getActor(), request.getSubject(), from, to), page, size);

        QueryAuditTrailResponse.Builder response = QueryAuditTrailResponse.newBuilder()
                .setTotalCount(result.getTotalElements())
                .setPage(page)
                .setPageSize(size);
        result.forEach(e -> response.addEvents(ProtoMapper.toProto(e)));
        responseObserver.onNext(response.build());
        responseObserver.onCompleted();
    }

    @Override
    public void replayEvents(ReplayEventsRequest request, StreamObserver<AuditEvent> responseObserver) {
        if (request.getFromSequence() < 0) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription("from_sequence doit être positif").asRuntimeException());
            return;
        }
        ServerCallStreamObserver<AuditEvent> call = (ServerCallStreamObserver<AuditEvent>) responseObserver;
        long sent = ledger.replay(request.getFromSequence(), request.getTypePrefixesList(),
                () -> !call.isCancelled(),
                entry -> call.onNext(ProtoMapper.toProto(entry)));
        if (call.isCancelled()) {
            log.info("Replay interrompu par le client après {} événements", sent);
            return;
        }
        log.info("Replay terminé : {} événements depuis la position {}", sent, request.getFromSequence());
        call.onCompleted();
    }

    @Override
    public void verifyChain(VerifyChainRequest request, StreamObserver<VerifyChainResponse> responseObserver) {
        ChainVerification v = ledger.verifyChain();
        if (!v.valid()) {
            log.error("CHAÎNE D'AUDIT ROMPUE à l'entrée {} : {}", v.firstInvalidSequence(), v.reason());
        }
        responseObserver.onNext(VerifyChainResponse.newBuilder()
                .setValid(v.valid())
                .setCheckedCount(v.checkedCount())
                .setFirstInvalidSequence(v.firstInvalidSequence())
                .setReason(v.reason())
                .setHeadHash(v.headHash())
                .build());
        responseObserver.onCompleted();
    }
}
