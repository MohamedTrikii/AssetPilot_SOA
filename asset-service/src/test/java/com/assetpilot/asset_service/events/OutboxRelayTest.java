package com.assetpilot.asset_service.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Outbox (US-075) : rien n'est perdu quand RabbitMQ tombe, rien n'est écrit si la transaction est annulée. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OutboxRelayTest {

    @Autowired
    OutboxEventRepository repository;

    @Autowired
    PlatformTransactionManager transactionManager;

    @SuppressWarnings("unchecked")
    final ObjectProvider<Tracer> tracer = mock(ObjectProvider.class);
    @SuppressWarnings("unchecked")
    final ObjectProvider<Propagator> propagator = mock(ObjectProvider.class);
    final RabbitTemplate rabbit = mock(RabbitTemplate.class);

    OutboxEventPublisher publisher;
    OutboxRelay relay;
    TransactionTemplate tx;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        publisher = new OutboxEventPublisher(repository, new ObjectMapper().registerModule(new JavaTimeModule()),
                tracer, propagator);
        relay = new OutboxRelay(repository, rabbit, "assetpilot.events", 50, Duration.ofSeconds(1),
                Duration.ofDays(7), tracer, propagator);
        tx = new TransactionTemplate(transactionManager);
    }

    @Test
    void eventsWaitWhileRabbitMqIsDownThenLeaveInOrder() {
        tx.executeWithoutResult(s -> {
            publisher.publish(DomainEvent.of(EventTypes.EQUIPMENT_ASSIGNED, Map.of("equipmentId", 1)));
            publisher.publish(DomainEvent.of(EventTypes.EQUIPMENT_RETURNED, Map.of("equipmentId", 1)));
        });
        when(rabbit.invoke(any())).thenThrow(new AmqpConnectException(new java.net.ConnectException("refused")))
                .thenReturn(null);

        // RabbitMQ arrêté : rien n'est publié, l'échec est noté sur le premier événement
        assertThat(publishBatch()).isZero();
        assertThat(repository.countByPublishedAtIsNull()).isEqualTo(2);
        assertThat(repository.findAll()).anySatisfy(e -> assertThat(e.getLastError()).contains("refused"));

        // RabbitMQ relancé : les deux événements partent au cycle suivant
        assertThat(publishBatch()).isEqualTo(2);
        assertThat(repository.countByPublishedAtIsNull()).isZero();
    }

    private int publishBatch() {
        Integer published = tx.execute(s -> relay.publishPending());
        return published == null ? 0 : published;
    }

    @Test
    void rolledBackTransactionLeavesNoEvent() {
        tx.executeWithoutResult(s -> {
            publisher.publish(DomainEvent.of(EventTypes.EQUIPMENT_ASSIGNED, Map.of("equipmentId", 1)));
            s.setRollbackOnly();
        });
        assertThat(repository.count()).isZero();
    }
}
