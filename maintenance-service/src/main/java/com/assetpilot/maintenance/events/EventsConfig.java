package com.assetpilot.maintenance.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.time.Duration;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Événements RabbitMQ, activés par {@code assetpilot.events.enabled=true} (Docker Compose).
 * Publication par outbox transactionnelle (US-075) : {@link OutboxEventPublisher} puis {@link OutboxRelay}.
 * Désactivés par défaut : en local et en test, aucun broker n'est nécessaire.
 */
@Configuration
@EnableScheduling
public class EventsConfig {

    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
    TopicExchange eventsExchange(@Value("${assetpilot.events.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
    EventPublisher outboxEventPublisher(OutboxEventRepository repository, ObjectMapper objectMapper,
                                        ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        return new OutboxEventPublisher(repository, objectMapper, tracer, propagator);
    }

    /** Relais de l'outbox vers RabbitMQ (US-075) */
    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
    OutboxRelay outboxRelay(OutboxEventRepository repository, RabbitTemplate rabbitTemplate,
                            @Value("${assetpilot.events.exchange}") String exchange,
                            @Value("${assetpilot.events.outbox.batch-size:50}") int batchSize,
                            @Value("${assetpilot.events.outbox.confirm-timeout:PT5S}") Duration confirmTimeout,
                            @Value("${assetpilot.events.outbox.retention:P7D}") Duration retention,
                            ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        return new OutboxRelay(repository, rabbitTemplate, exchange, batchSize, confirmTimeout, retention,
                tracer, propagator);
    }

    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "false", matchIfMissing = true)
    EventPublisher noOpEventPublisher() {
        return event -> { };
    }
}
