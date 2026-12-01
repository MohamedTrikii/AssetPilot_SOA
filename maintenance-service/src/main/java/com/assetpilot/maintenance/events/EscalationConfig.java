package com.assetpilot.maintenance.events;

import com.assetpilot.maintenance.service.EscalationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/**
 * Escalade par message différé RabbitMQ (US-071), active si les événements et l'escalade le sont.
 * <pre>
 * assetpilot.events --maintenance.request.created--> maintenance-service.escalation.wait  (TTL = délai, sans consommateur)
 *     message expiré --> (exchange par défaut) --> maintenance-service.escalation.due --> {@link EscalationListener}
 *     échec du traitement --> assetpilot.events.dlx --> maintenance-service.escalation.dlq
 * </pre>
 * Le TTL fait partie des arguments de la file : pour changer le délai sur un broker existant, supprimer
 * d'abord la file {@code maintenance-service.escalation.wait} (RabbitMQ refuse de redéclarer une file
 * avec d'autres arguments).
 */
@Configuration
@ConditionalOnExpression("${assetpilot.events.enabled:false} and ${assetpilot.escalation.enabled:true}")
public class EscalationConfig {

    @Bean
    Declarables escalationTopology(@Value("${assetpilot.events.exchange}") String exchangeName,
                                   @Value("${assetpilot.events.dead-letter-exchange:assetpilot.events.dlx}") String dlxName,
                                   @Value("${assetpilot.escalation.wait-queue}") String waitQueue,
                                   @Value("${assetpilot.escalation.due-queue}") String dueQueue,
                                   @Value("${assetpilot.escalation.dead-letter-queue}") String dlqName,
                                   @Value("${assetpilot.escalation.delay:30m}") Duration delay) {
        TopicExchange exchange = new TopicExchange(exchangeName, true, false);
        DirectExchange deadLetterExchange = new DirectExchange(dlxName, true, false);
        Queue wait = QueueBuilder.durable(waitQueue)
                .ttl((int) Math.min(delay.toMillis(), Integer.MAX_VALUE))
                .deadLetterExchange("")
                .deadLetterRoutingKey(dueQueue)
                .build();
        Queue due = QueueBuilder.durable(dueQueue)
                .deadLetterExchange(dlxName)
                .deadLetterRoutingKey(dueQueue)
                .build();
        Queue dlq = QueueBuilder.durable(dlqName).build();
        Binding created = BindingBuilder.bind(wait).to(exchange).with(EventTypes.REQUEST_CREATED);
        Binding deadLetters = BindingBuilder.bind(dlq).to(deadLetterExchange).with(dueQueue);
        return new Declarables(exchange, deadLetterExchange, wait, due, dlq, created, deadLetters);
    }

    /** Reçoit chaque demande arrivée à échéance et l'escalade si personne ne l'a prise en charge. */
    @Component
    @ConditionalOnExpression("${assetpilot.events.enabled:false} and ${assetpilot.escalation.enabled:true}")
    static class EscalationListener {

        private static final Logger log = LoggerFactory.getLogger(EscalationListener.class);

        private final EscalationService escalation;
        private final ObjectMapper objectMapper;

        EscalationListener(EscalationService escalation, ObjectMapper objectMapper) {
            this.escalation = escalation;
            this.objectMapper = objectMapper;
        }

        @RabbitListener(queues = "${assetpilot.escalation.due-queue}")
        void onDue(Message message) {
            String requestId;
            try {
                JsonNode event = objectMapper.readTree(message.getBody());
                requestId = event.path("data").path("maintenanceRequestId").asText(null);
            } catch (IOException e) {
                throw new AmqpRejectAndDontRequeueException("Message d'escalade illisible", e);
            }
            if (requestId == null || requestId.isBlank()) {
                throw new AmqpRejectAndDontRequeueException("Message d'escalade sans maintenanceRequestId");
            }
            log.debug("Échéance d'escalade de la demande {}", requestId);
            escalation.escalateIfUnhandled(requestId);
        }
    }
}
