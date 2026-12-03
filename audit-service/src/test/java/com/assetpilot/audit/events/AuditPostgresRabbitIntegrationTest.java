package com.assetpilot.audit.events;

import com.assetpilot.audit.store.AuditEventEntity;
import com.assetpilot.audit.store.AuditEventRepository;
import com.assetpilot.audit.store.AuditLedger;
import com.assetpilot.audit.store.ChainVerification;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static com.assetpilot.audit.TestEvents.equipmentAssigned;
import static com.assetpilot.audit.TestEvents.interventionCompleted;
import static com.assetpilot.audit.TestEvents.newAssetId;
import static com.assetpilot.audit.TestEvents.requestCreated;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * Bout en bout avec un vrai PostgreSQL (trigger plpgsql) et un vrai RabbitMQ : tous les événements
 * de l'exchange sont journalisés une seule fois, la base refuse UPDATE/DELETE/TRUNCATE, une
 * falsification faite en contournant le trigger est détectée, et le replay restitue la chaîne.
 * Ignoré si Docker est absent.
 */
@Testcontainers(disabledWithoutDocker = true)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest(properties = {
        "grpc.server.port=-1",
        "grpc.server.in-process-name=audit-it",
        "server.port=0",
        "assetpilot.events.enabled=true",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms"
})
class AuditPostgresRabbitIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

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
    AuditEventRepository repository;

    @Autowired
    AuditLedger ledger;

    @Autowired
    JdbcTemplate jdbc;

    private void publish(DomainEvent event) throws Exception {
        publishRaw(event.type(), objectMapper.writeValueAsBytes(event));
    }

    private void publishRaw(String routingKey, byte[] body) {
        Message message = MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
        rabbitTemplate.send("assetpilot.events", routingKey, message);
    }

    @Test
    @Order(1)
    void everyEventOfTheExchangeIsJournaledOnce() throws Exception {
        String asset = newAssetId();
        DomainEvent created = requestCreated(asset, "employee-3");
        publish(created);
        publish(equipmentAssigned(asset, 3));
        publish(interventionCompleted(asset));
        // Type inconnu des autres services : le journal le prend quand même (clé #)
        publish(new DomainEvent(java.util.UUID.randomUUID().toString(), "license.assigned", "license-service",
                java.time.Instant.now(), java.util.Map.of("licenseId", 1)));
        publish(created); // redélivrance : ignorée

        await().atMost(Duration.ofSeconds(15)).until(() -> repository.count() == 4);
        Thread.sleep(500);
        assertThat(repository.count()).isEqualTo(4);
        assertThat(ledger.verifyChain().valid()).isTrue();

        // Message illisible : dans la DLQ, la chaîne n'est pas touchée
        publishRaw("asset.broken", "pas du json".getBytes(StandardCharsets.UTF_8));
        await().atMost(Duration.ofSeconds(15)).until(() ->
                rabbitAdmin.getQueueInfo("audit-service.events.dlq").getMessageCount() == 1);
        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    @Order(2)
    void postgresRefusesUpdateDeleteAndTruncate() {
        assertThatThrownBy(() -> jdbc.update("UPDATE audit_events SET actor = 'mallory'"))
                .rootCause().hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_events"))
                .rootCause().hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.execute("TRUNCATE audit_events"))
                .rootCause().hasMessageContaining("ajout seul");
        assertThat(repository.count()).isEqualTo(4);
    }

    @Test
    @Order(3)
    void replayRestoresTheWholeChain() {
        List<AuditEventEntity> replayed = new ArrayList<>();
        ledger.replay(0, List.of(), () -> true, replayed::add);
        assertThat(replayed).extracting(AuditEventEntity::getSequence).containsExactly(1L, 2L, 3L, 4L);
        for (int i = 1; i < replayed.size(); i++) {
            assertThat(replayed.get(i).getPreviousHash()).isEqualTo(replayed.get(i - 1).getHash());
        }
    }

    @Test
    @Order(4)
    void tamperingBehindTheTriggerIsDetected() {
        // Un administrateur de la base désactive le trigger pour réécrire l'histoire
        jdbc.execute("ALTER TABLE audit_events DISABLE TRIGGER audit_events_no_update_delete");
        jdbc.update("UPDATE audit_events SET actor = 'mallory' WHERE sequence = 2");
        jdbc.execute("ALTER TABLE audit_events ENABLE TRIGGER audit_events_no_update_delete");

        ChainVerification v = ledger.verifyChain();
        assertThat(v.valid()).isFalse();
        assertThat(v.firstInvalidSequence()).isEqualTo(2);
    }
}
