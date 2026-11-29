package com.assetpilot.asset_service.events;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

/**
 * Relais de l'outbox (US-075) : publie les événements en attente sur RabbitMQ, dans l'ordre, et
 * attend la confirmation du broker avant de les marquer comme publiés (livraison « au moins une
 * fois » ; les consommateurs sont idempotents grâce à eventId). Au premier échec, le lot s'arrête
 * et reprend au cycle suivant : RabbitMQ relancé, les événements accumulés partent dans l'ordre.
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final int batchSize;
    private final Duration confirmTimeout;
    private final Duration retention;
    private final ObjectProvider<Tracer> tracer;
    private final ObjectProvider<Propagator> propagator;

    public OutboxRelay(OutboxEventRepository repository, RabbitTemplate rabbitTemplate, String exchange,
                       int batchSize, Duration confirmTimeout, Duration retention,
                       ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.batchSize = batchSize;
        this.confirmTimeout = confirmTimeout;
        this.retention = retention;
        this.tracer = tracer;
        this.propagator = propagator;
    }

    /** Publie un lot ; renvoie le nombre d'événements publiés. */
    @Scheduled(fixedDelayString = "${assetpilot.events.outbox.poll-interval:PT1S}")
    @Transactional
    public int publishPending() {
        List<OutboxEvent> pending = repository.findPending(PageRequest.of(0, batchSize));
        int published = 0;
        for (OutboxEvent event : pending) {
            try {
                send(event);
                event.markPublished(Instant.now());
                published++;
            } catch (RuntimeException e) {
                event.markFailed(e.getMessage());
                log.warn("Événement {} ({}) non publié, nouvel essai au prochain cycle : {}",
                        event.getType(), event.getId(), e.getMessage());
                break;
            }
        }
        if (published > 0) {
            log.info("{} événement(s) publié(s) depuis l'outbox", published);
        }
        return published;
    }

    /** Purge quotidienne des événements publiés depuis plus que la durée de rétention. */
    @Scheduled(cron = "${assetpilot.events.outbox.purge-cron:0 30 3 * * *}")
    @Transactional
    public int purgePublished() {
        return repository.deletePublishedBefore(Instant.now().minus(retention));
    }

    private void send(OutboxEvent event) {
        Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding("UTF-8")
                .setMessageId(event.getId())
                .setType(event.getType())
                .setAppId(event.getSource())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        Span span = childOfOrigin(event);
        try (Tracer.SpanInScope ignored = span != null ? tracer.getObject().withSpan(span) : null) {
            // Canal avec confirmations : l'événement n'est marqué publié qu'une fois accepté par le broker
            rabbitTemplate.invoke(operations -> {
                operations.send(exchange, event.getType(), message);
                operations.waitForConfirmsOrDie(confirmTimeout.toMillis());
                return null;
            });
        } catch (RuntimeException e) {
            if (span != null) {
                span.error(e);
            }
            throw e;
        } finally {
            if (span != null) {
                span.end();
            }
        }
    }

    /** Span rattaché à la requête d'origine : la trace Jaeger reste continue malgré le passage par la table. */
    private Span childOfOrigin(OutboxEvent event) {
        Tracer t = tracer.getIfAvailable();
        Propagator p = propagator.getIfAvailable();
        if (t == null || p == null || event.getTraceContext() == null) {
            return null;
        }
        Map<String, String> carrier = Map.of("traceparent", event.getTraceContext());
        return p.extract(carrier, Map::get).name("outbox publish " + event.getType()).start();
    }
}
