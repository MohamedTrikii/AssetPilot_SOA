package com.assetpilot.asset_service.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Événements RabbitMQ, activés par {@code assetpilot.events.enabled=true} (Docker Compose).
 * Désactivés par défaut : en local et en test, aucun broker n'est nécessaire.
 * <pre>
 * assetpilot.events (topic) --maintenance.intervention.completed / cancelled--> asset-service.maintenance-events
 *     message rejeté après les tentatives --> assetpilot.events.dlx --> asset-service.maintenance-events.dlq
 * </pre>
 */
@Configuration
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
    EventPublisher rabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper,
                                        @Value("${assetpilot.events.exchange}") String exchange) {
        return new RabbitEventPublisher(rabbitTemplate, objectMapper, exchange);
    }

    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "false", matchIfMissing = true)
    EventPublisher noOpEventPublisher() {
        return event -> { };
    }
}
