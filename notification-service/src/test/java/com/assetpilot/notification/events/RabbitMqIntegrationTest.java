package com.assetpilot.notification.events;

import com.assetpilot.notification.repository.NotificationRepository;
import com.assetpilot.notification.service.Recipients;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static com.assetpilot.notification.TestEvents.assigned;
import static com.assetpilot.notification.TestEvents.interventionCompleted;
import static com.assetpilot.notification.TestEvents.newAssetId;
import static com.assetpilot.notification.TestEvents.newEmployeeId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Bout en bout avec un vrai RabbitMQ : publication sur l'exchange assetpilot.events comme le font
 * Maintenance et Asset, consommation, idempotence et file d'erreurs. Ignoré si Docker est absent.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "grpc.server.port=-1",
        "grpc.server.in-process-name=notification-rabbit-test",
        "server.port=0",
        "assetpilot.events.enabled=true",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms"
})
class RabbitMqIntegrationTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    RabbitTemplate rabbitTemplate;

    @Autowired
    RabbitAdmin rabbitAdmin;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    NotificationRepository notifications;

    private void publish(DomainEvent event) throws Exception {
        publishRaw(event.type(), objectMapper.writeValueAsBytes(event));
    }

    private void publishRaw(String routingKey, byte[] body) {
        Message message = MessageBuilder.withBody(body)
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .build();
        rabbitTemplate.send("assetpilot.events", routingKey, message);
    }

    @Test
    void eventsPublishedOnTheExchangeBecomeNotifications() throws Exception {
        String asset = newAssetId();
        long employee = newEmployeeId();
        String recipient = Recipients.employee(employee);

        publish(assigned(asset, employee));
        await().atMost(10, TimeUnit.SECONDS)
                .until(() -> notifications.countByRecipientAndReadAtIsNull(recipient) == 1);

        DomainEvent completed = interventionCompleted(asset, "INT-20");
        publish(completed);
        publish(completed); // redélivrance : ne doit rien créer de plus

        await().atMost(10, TimeUnit.SECONDS)
                .until(() -> notifications.findByEventId(completed.eventId()).size() == 2);
        await().during(Duration.ofSeconds(1)).atMost(3, TimeUnit.SECONDS)
                .until(() -> notifications.findByEventId(completed.eventId()).size() == 2);
        assertThat(notifications.findByEventId(completed.eventId()))
                .extracting(n -> n.getRecipient())
                .containsExactlyInAnyOrder(recipient, Recipients.IT_SERVICE);
        assertThat(notifications.countByRecipientAndReadAtIsNull(recipient)).isEqualTo(2);
    }

    @Test
    void unreadableOrIncompleteMessagesGoToTheDeadLetterQueue() {
        publishRaw("maintenance.request.created", "pas du JSON".getBytes(StandardCharsets.UTF_8));
        publishRaw("maintenance.intervention.completed",
                "{\"eventId\":\"e-incomplet\",\"type\":\"maintenance.intervention.completed\",\"data\":{}}"
                        .getBytes(StandardCharsets.UTF_8));

        await().atMost(15, TimeUnit.SECONDS).until(() -> dlqDepth() == 2);
        Message dead = rabbitTemplate.receive("notification-service.events.dlq", 2000);
        assertThat(dead).isNotNull();
        assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isIn("pas du JSON",
                "{\"eventId\":\"e-incomplet\",\"type\":\"maintenance.intervention.completed\",\"data\":{}}");
        assertThat(notifications.findByEventId("e-incomplet")).isEmpty();
    }

    private int dlqDepth() {
        var info = rabbitAdmin.getQueueInfo("notification-service.events.dlq");
        return info == null ? 0 : info.getMessageCount();
    }
}
