package com.assetpilot.maintenance.events;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US-071 : avec les événements activés, la file d'attente à TTL renvoie chaque demande créée vers la file
 * d'échéance, écoutée par le service. Les listeners ne démarrent pas : aucun broker n'est nécessaire.
 */
@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=maintenance-escalation-topology",
        "server.port=0", "assetpilot.events.enabled=true", "assetpilot.escalation.delay=2m",
        "spring.rabbitmq.listener.simple.auto-startup=false", "assetpilot.events.outbox.poll-interval=3600000"})
class EscalationTopologyTest {

    @Autowired
    Declarables escalationTopology;

    @Autowired
    RabbitListenerEndpointRegistry listeners;

    @Test
    void waitQueueDelaysCreatedRequestsThenDeadLettersThemToTheDueQueue() {
        Queue wait = escalationTopology.getDeclarablesByType(Queue.class).stream()
                .filter(q -> q.getName().equals("maintenance-service.escalation.wait")).findFirst().orElseThrow();
        assertThat(wait.getArguments())
                .containsEntry("x-message-ttl", 120_000)
                .containsEntry("x-dead-letter-exchange", "")
                .containsEntry("x-dead-letter-routing-key", "maintenance-service.escalation.due");

        assertThat(escalationTopology.getDeclarablesByType(Binding.class))
                .anySatisfy(b -> {
                    assertThat(b.getDestination()).isEqualTo("maintenance-service.escalation.wait");
                    assertThat(b.getExchange()).isEqualTo("assetpilot.events");
                    assertThat(b.getRoutingKey()).isEqualTo(EventTypes.REQUEST_CREATED);
                });
        assertThat(listeners.getListenerContainers()).hasSize(1);
    }
}
