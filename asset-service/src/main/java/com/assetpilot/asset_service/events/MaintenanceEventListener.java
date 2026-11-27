package com.assetpilot.asset_service.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Consomme la file {@code asset-service.maintenance-events}. Un message illisible ou incomplet part
 * directement dans la DLQ ; une erreur technique est retentée avant la DLQ.
 */
@Component
@ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
public class MaintenanceEventListener {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceEventListener.class);

    private final ObjectMapper objectMapper;
    private final MaintenanceEventHandler handler;

    public MaintenanceEventListener(ObjectMapper objectMapper, MaintenanceEventHandler handler) {
        this.objectMapper = objectMapper;
        this.handler = handler;
    }

    @RabbitListener(queues = "${assetpilot.events.queue}")
    public void onMessage(Message message) {
        DomainEvent event;
        try {
            event = objectMapper.readValue(message.getBody(), DomainEvent.class);
        } catch (IOException e) {
            log.warn("Message illisible rejeté vers la DLQ : {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException("Message illisible", e);
        }
        try {
            handler.handle(event);
        } catch (IllegalArgumentException e) {
            log.warn("Événement invalide rejeté vers la DLQ : {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }
    }
}
