package com.assetpilot.notification.events;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ du service, déclarée au démarrage (idempotent) :
 * <pre>
 * assetpilot.events (topic) --maintenance.#, asset.#--> notification-service.events
 *     message rejeté après les tentatives --> assetpilot.events.dlx --> notification-service.events.dlq
 * </pre>
 */
@Configuration
@ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
public class RabbitTopologyConfig {

    @Bean
    Declarables notificationTopology(@Value("${assetpilot.events.exchange}") String exchangeName,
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

        Binding maintenance = BindingBuilder.bind(queue).to(exchange).with("maintenance.#");
        Binding asset = BindingBuilder.bind(queue).to(exchange).with("asset.#");
        Binding deadLetters = BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(queueName);
        return new Declarables(exchange, deadLetterExchange, queue, deadLetterQueue, maintenance, asset, deadLetters);
    }
}
