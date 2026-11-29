package com.assetpilot.asset_service.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.time.Duration;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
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
 * <pre>
 * assetpilot.events (topic) --maintenance.intervention.completed / cancelled--> asset-service.maintenance-events
 *     message rejeté après les tentatives --> assetpilot.events.dlx --> asset-service.maintenance-events.dlq
 * </pre>
 */
@Configuration
@EnableScheduling
public class EventsConfig {

    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
    Declarables assetEventsTopology(@Value("${assetpilot.events.exchange}") String exchangeName,
                                    @Value("${assetpilot.events.queue}") String queueName,
                                    @Value("${assetpilot.events.dead-letter-exchange}") String dlxName,
                                    @Value("${assetpilot.events.dead-letter-queue}") String dlqName) {
        TopicExchange exchange = new TopicExchange(exchangeName, true, false);
        DirectExchange deadLetterExchange = new DirectExchange(dlxName, true, false);
        Queue queue = QueueBuilder.durable(queueName)
                .deadLetterExchange(dlxName)
                .deadLetterRoutingKey(queueName)
                .build();
        Queue deadLetterQueue = QueueBuilder.durable(dlqName).build();
        Binding completed = BindingBuilder.bind(queue).to(exchange).with(EventTypes.INTERVENTION_COMPLETED);
        Binding cancelled = BindingBuilder.bind(queue).to(exchange).with(EventTypes.INTERVENTION_CANCELLED);
        Binding deadLetters = BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(queueName);
        return new Declarables(exchange, deadLetterExchange, queue, deadLetterQueue, completed, cancelled, deadLetters);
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
