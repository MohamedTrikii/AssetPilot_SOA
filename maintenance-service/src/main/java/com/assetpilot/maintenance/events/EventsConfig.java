package com.assetpilot.maintenance.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Événements RabbitMQ, activés par {@code assetpilot.events.enabled=true} (Docker Compose).
 * Désactivés par défaut : en local et en test, aucun broker n'est nécessaire.
 */
@Configuration
public class EventsConfig {

    @Bean
    @ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
    TopicExchange eventsExchange(@Value("${assetpilot.events.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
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
