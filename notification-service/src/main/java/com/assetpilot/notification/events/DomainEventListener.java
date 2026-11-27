package com.assetpilot.notification.events;

import com.assetpilot.notification.service.InvalidEventException;
import com.assetpilot.notification.service.NotificationService;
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
 * Consomme la file {@code notification-service.events}. Un message illisible ou incomplet est
 * rejeté sans nouvelle tentative et part dans la DLQ ; une erreur technique est retentée
 * (3 tentatives, voir spring.rabbitmq.listener.simple.retry) avant la DLQ.
 */
@Component
@ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
public class DomainEventListener {

    private static final Logger log = LoggerFactory.getLogger(DomainEventListener.class);

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    public DomainEventListener(ObjectMapper objectMapper, NotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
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
            notificationService.handle(event);
        } catch (InvalidEventException e) {
            log.warn("Événement invalide rejeté vers la DLQ : {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }
    }
}
