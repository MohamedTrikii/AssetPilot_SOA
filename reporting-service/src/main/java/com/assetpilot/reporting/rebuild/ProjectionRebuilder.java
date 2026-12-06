package com.assetpilot.reporting.rebuild;

import com.assetpilot.audit.grpc.v1.AuditEvent;
import com.assetpilot.audit.grpc.v1.AuditServiceGrpc;
import com.assetpilot.audit.grpc.v1.ReplayEventsRequest;
import com.assetpilot.reporting.events.DomainEvent;
import com.assetpilot.reporting.projection.Projector;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Reconstruit tous les read models à partir du journal d'audit (source de vérité) :
 * <ol>
 *   <li>met en pause la consommation RabbitMQ (les nouveaux événements attendent dans la file) ;</li>
 *   <li>vide les read models ;</li>
 *   <li>rejoue chaque événement via gRPC Audit.ReplayEvents (server streaming), dans l'ordre ;</li>
 *   <li>relance la consommation : les événements arrivés entre-temps sont appliqués, ceux déjà
 *       rejoués sont ignorés (idempotence sur eventId).</li>
 * </ol>
 */
@Service
public class ProjectionRebuilder {

    private static final Logger log = LoggerFactory.getLogger(ProjectionRebuilder.class);
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() { };
    private static final Duration DEADLINE = Duration.ofMinutes(5);

    private final Projector projector;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<RabbitListenerEndpointRegistry> listeners;
    private final ReentrantLock lock = new ReentrantLock();

    @GrpcClient("audit")
    private AuditServiceGrpc.AuditServiceBlockingStub audit;

    public ProjectionRebuilder(Projector projector, ObjectMapper objectMapper,
                               ObjectProvider<RabbitListenerEndpointRegistry> listeners) {
        this.projector = projector;
        this.objectMapper = objectMapper;
        this.listeners = listeners;
    }

    public RebuildResult rebuild() {
        if (!lock.tryLock()) {
            throw new RebuildException("Une reconstruction est déjà en cours");
        }
        long started = System.nanoTime();
        RabbitListenerEndpointRegistry registry = listeners.getIfAvailable();
        try {
            if (registry != null) {
                registry.stop();
            }
            projector.clearAll();
            long replayed = 0;
            long applied = 0;
            Iterator<AuditEvent> stream = audit.withDeadlineAfter(DEADLINE.toMillis(), TimeUnit.MILLISECONDS)
                    .replayEvents(ReplayEventsRequest.newBuilder().setFromSequence(0).build());
            while (stream.hasNext()) {
                AuditEvent entry = stream.next();
                replayed++;
                if (projector.apply(toDomainEvent(entry))) {
                    applied++;
                }
            }
            projector.markRebuilt(replayed);
            long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            log.info("Projections reconstruites : {} événements rejoués, {} projetés, en {} ms", replayed, applied, ms);
            return new RebuildResult(replayed, applied, ms);
        } catch (StatusRuntimeException e) {
            throw new RebuildException("Journal d'audit injoignable : " + e.getStatus().getCode(), e);
        } finally {
            if (registry != null) {
                registry.start();
            }
            lock.unlock();
        }
    }

    private DomainEvent toDomainEvent(AuditEvent entry) {
        Map<String, Object> data;
        try {
            data = objectMapper.readValue(entry.getPayloadJson(), MAP);
        } catch (IOException e) {
            log.warn("Payload illisible dans le journal (entrée {}), données ignorées", entry.getSequence());
            data = Map.of();
        }
        Instant occurredAt = Instant.ofEpochSecond(entry.getOccurredAt().getSeconds(), entry.getOccurredAt().getNanos());
        return new DomainEvent(entry.getEventId(), entry.getType(), entry.getSource(), occurredAt, data);
    }

    public record RebuildResult(long replayedEvents, long projectedEvents, long durationMs) {
    }

    public static class RebuildException extends RuntimeException {
        public RebuildException(String message) {
            super(message);
        }

        public RebuildException(String message, Throwable cause) {
            super(message, cause);
        }
    }

}
