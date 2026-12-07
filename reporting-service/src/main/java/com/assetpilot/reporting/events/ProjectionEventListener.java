package com.assetpilot.reporting.events;

import com.assetpilot.reporting.projection.Projector;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Mise à jour continue des projections depuis la file reporting-service.events. */
@Component
@ConditionalOnProperty(name = "assetpilot.events.enabled", havingValue = "true")
public class ProjectionEventListener {

    private static final Logger log = LoggerFactory.getLogger(ProjectionEventListener.class);

    private final ObjectMapper objectMapper;
    private final Projector projector;

    public ProjectionEventListener(ObjectMapper objectMapper, Projector projector) {
        this.objectMapper = objectMapper;
        this.projector = projector;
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
        projector.apply(event);
    }
}
