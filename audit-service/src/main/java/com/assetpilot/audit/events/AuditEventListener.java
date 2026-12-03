package com.assetpilot.audit.events;

import com.assetpilot.audit.store.AuditLedger;
import com.assetpilot.audit.store.InvalidAuditEventException;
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
 * Consomme la file {@code audit-service.events} et journalise chaque événement. Un message
 * illisible ou incomplet part dans la DLQ ; une erreur technique (base indisponible) est retentée.
 */
@Component
@ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
public class AuditEventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditEventListener.class);

    private final ObjectMapper objectMapper;
    private final AuditLedger ledger;

    public AuditEventListener(ObjectMapper objectMapper, AuditLedger ledger) {
        this.objectMapper = objectMapper;
        this.ledger = ledger;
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
            ledger.append(event);
        } catch (InvalidAuditEventException e) {
            log.warn("Événement invalide rejeté vers la DLQ : {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }
    }
}
