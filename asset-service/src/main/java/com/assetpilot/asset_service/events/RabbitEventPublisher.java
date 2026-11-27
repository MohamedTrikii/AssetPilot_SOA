package com.assetpilot.asset_service.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * Publie l'événement en JSON, message persistant, routing key = type de l'événement.
 * Si RabbitMQ est indisponible, l'erreur est journalisée : l'opération métier est déjà validée.
 */
public class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final String exchange;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper, String exchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = exchange;
    }

    @Override
    public void publish(DomainEvent event) {
        try {
            Message message = MessageBuilder.withBody(objectMapper.writeValueAsBytes(event))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding("UTF-8")
                    .setMessageId(event.eventId())
                    .setType(event.type())
                    .setAppId(event.source())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .build();
            rabbitTemplate.send(exchange, event.type(), message);
            log.info("Événement {} publié ({})", event.type(), event.eventId());
        } catch (JsonProcessingException | AmqpException e) {
            log.warn("Événement {} ({}) non publié : {}", event.type(), event.eventId(), e.getMessage());
        }
    }
}
