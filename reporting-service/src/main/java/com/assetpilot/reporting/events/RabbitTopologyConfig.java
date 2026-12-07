package com.assetpilot.reporting.events;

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
 * Topologie RabbitMQ du côté lecture :
 * <pre>
 * assetpilot.events --asset.#, maintenance.#, license.#--> reporting-service.events
 *     rejet --> assetpilot.events.dlx --> reporting-service.events.dlq
 * </pre>
 */
@Configuration
@ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
public class RabbitTopologyConfig {

    @Bean
    Declarables reportingTopology(@Value("${assetpilot.events.exchange}") String exchangeName,
                                  @Value("${assetpilot.events.queue}") String queueName,
                                  @Value("${assetpilot.events.dead-letter-exchange}") String dlxName,
                                  @Value("${assetpilot.events.dead-letter-queue}") String dlqName) {
        TopicExchange exchange = new TopicExchange(exchangeName, true, false);
        DirectExchange dlx = new DirectExchange(dlxName, true, false);
        Queue queue = QueueBuilder.durable(queueName).deadLetterExchange(dlxName).deadLetterRoutingKey(queueName).build();
        Queue dlq = QueueBuilder.durable(dlqName).build();
        return new Declarables(exchange, dlx, queue, dlq,
                BindingBuilder.bind(queue).to(exchange).with("asset.#"),
                BindingBuilder.bind(queue).to(exchange).with("maintenance.#"),
                BindingBuilder.bind(queue).to(exchange).with("license.#"),
                BindingBuilder.bind(dlq).to(dlx).with(queueName));
    }
}
