package com.assetpilot.maintenance.events;

import com.assetpilot.maintenance.model.InterventionStatus;
import com.assetpilot.maintenance.service.MaintenanceBusinessService;
import com.assetpilot.maintenance.service.MaintenanceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Événements métier publiés par le Maintenance Service (contrat consommé par Asset et Notification).
 */
@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=maintenance-events-test",
        "server.port=0"})
class MaintenanceEventsTest {

    @TestConfiguration
    static class RecordingConfig {
        @Bean
        @Primary
        RecordingEventPublisher recordingEventPublisher() {
            return new RecordingEventPublisher();
        }
    }

    static class RecordingEventPublisher implements EventPublisher {
        final List<DomainEvent> events = new CopyOnWriteArrayList<>();

        @Override
        public void publish(DomainEvent event) {
            events.add(event);
        }
    }

    @Autowired
    MaintenanceBusinessService service;

    @Autowired
    RecordingEventPublisher recorder;

    @BeforeEach
    void reset() {
        recorder.events.clear();
    }

    @Test
    void lifecyclePublishesOneEventPerChangeWithRoutingKeyAndPayload() {
        var request = service.createRequest("AST-001", "Écran qui clignote");
        var intervention = service.scheduleIntervention(request.getId(), Instant.now().plusSeconds(3600));
        service.updateInterventionStatus(intervention.getId(), InterventionStatus.IN_PROGRESS);
        service.updateInterventionStatus(intervention.getId(), InterventionStatus.COMPLETED);

        assertThat(recorder.events).extracting(DomainEvent::type).containsExactly(
                EventTypes.REQUEST_CREATED,
                EventTypes.INTERVENTION_SCHEDULED,
                EventTypes.INTERVENTION_STATUS_CHANGED,
                EventTypes.INTERVENTION_COMPLETED);
        assertThat(recorder.events).allSatisfy(event -> {
            assertThat(event.eventId()).isNotBlank();
            assertThat(event.source()).isEqualTo("maintenance-service");
            assertThat(event.occurredAt()).isNotNull();
            assertThat(event.data()).containsEntry("assetId", "AST-001");
        });
        assertThat(recorder.events).extracting(DomainEvent::eventId).doesNotHaveDuplicates();

        assertThat(recorder.events.get(0).data())
                .containsEntry("maintenanceRequestId", request.getId())
                .containsEntry("description", "Écran qui clignote");
        assertThat(recorder.events.get(1).data())
                .containsEntry("interventionId", intervention.getId())
                .containsKey("scheduledAt");
        assertThat(recorder.events.get(3).data())
                .containsEntry("interventionId", intervention.getId())
                .containsEntry("previousStatus", "IN_PROGRESS")
                .containsEntry("status", "COMPLETED");
    }

    @Test
    void cancellationUsesItsOwnRoutingKey() {
        var request = service.createRequest("AST-002", "Clavier");
        var intervention = service.scheduleIntervention(request.getId(), Instant.now().plusSeconds(3600));
        recorder.events.clear();

        service.updateInterventionStatus(intervention.getId(), InterventionStatus.CANCELLED);

        assertThat(recorder.events).singleElement()
                .satisfies(event -> assertThat(event.type()).isEqualTo(EventTypes.INTERVENTION_CANCELLED));
    }

    @Test
    void rejectedOperationPublishesNothing() {
        var request = service.createRequest("AST-003", "Batterie");
        var intervention = service.scheduleIntervention(request.getId(), Instant.now().plusSeconds(3600));
        recorder.events.clear();

        assertThatThrownBy(() -> service.updateInterventionStatus(intervention.getId(), InterventionStatus.SCHEDULED))
                .isInstanceOf(MaintenanceException.class);

        assertThat(recorder.events).isEmpty();
    }
}
