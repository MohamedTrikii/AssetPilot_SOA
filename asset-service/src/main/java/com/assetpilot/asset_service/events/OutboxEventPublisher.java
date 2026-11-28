package com.assetpilot.asset_service.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publication par outbox (US-075) : l'événement est enregistré dans la transaction de l'opération
 * métier, puis envoyé à RabbitMQ par {@link OutboxRelay}. Si la transaction est annulée,
 * l'événement disparaît avec elle ; si RabbitMQ est arrêté, il attend dans la table.
 */
public class OutboxEventPublisher implements EventPublisher {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<Tracer> tracer;
    private final ObjectProvider<Propagator> propagator;

    public OutboxEventPublisher(OutboxEventRepository repository, ObjectMapper objectMapper,
                                ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.tracer = tracer;
        this.propagator = propagator;
    }

    @Override
    @Transactional
    public void publish(DomainEvent event) {
        try {
            repository.save(new OutboxEvent(event.eventId(), event.type(), event.source(),
                    objectMapper.writeValueAsString(event), traceContext(), event.occurredAt()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Événement " + event.type() + " non sérialisable", e);
        }
    }

    /** Avec l'outbox, l'écriture fait partie de la transaction : plus besoin d'attendre le commit. */
    @Override
    public void publishAfterCommit(DomainEvent event) {
        publish(event);
    }

    private String traceContext() {
        Tracer t = tracer.getIfAvailable();
        Propagator p = propagator.getIfAvailable();
        Span span = t != null ? t.currentSpan() : null;
        if (span == null || p == null) {
            return null;
        }
        Map<String, String> headers = new HashMap<>();
        p.inject(span.context(), headers, Map::put);
        return headers.get("traceparent");
    }
}
