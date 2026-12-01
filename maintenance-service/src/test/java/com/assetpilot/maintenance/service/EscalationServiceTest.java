package com.assetpilot.maintenance.service;

import com.assetpilot.maintenance.events.DomainEvent;
import com.assetpilot.maintenance.events.EventPublisher;
import com.assetpilot.maintenance.events.EventTypes;
import com.assetpilot.maintenance.model.InterventionStatus;
import com.assetpilot.maintenance.repository.MaintenanceRequestRepository;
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

/** US-071 : une demande restée OPEN est escaladée une seule fois ; une demande prise en charge ne l'est pas. */
@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=maintenance-escalation-test",
        "server.port=0", "assetpilot.escalation.delay=15m"})
class EscalationServiceTest {

    static final List<DomainEvent> EVENTS = new CopyOnWriteArrayList<>();

    @TestConfiguration
    static class RecordingConfig {
        @Bean
        @Primary
        EventPublisher recordingEventPublisher() {
            return EVENTS::add;
        }
    }

    @Autowired
    MaintenanceBusinessService maintenance;

    @Autowired
    EscalationService escalation;

    @Autowired
    MaintenanceRequestRepository requests;

    @BeforeEach
    void reset() {
        EVENTS.clear();
    }

    @Test
    void openRequestIsEscalatedOnceWithItsContext() {
        var request = maintenance.createRequest("AST-001", "Écran qui clignote");
        EVENTS.clear();

        assertThat(escalation.escalateIfUnhandled(request.getId())).isTrue();
        // Message livré une seconde fois : aucune nouvelle escalade
        assertThat(escalation.escalateIfUnhandled(request.getId())).isFalse();

        assertThat(EVENTS).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(EventTypes.REQUEST_ESCALATED);
            assertThat(event.data())
                    .containsEntry("maintenanceRequestId", request.getId())
                    .containsEntry("assetId", "AST-001")
                    .containsEntry("description", "Écran qui clignote")
                    .containsEntry("delayMinutes", 15L)
                    .containsKey("waitedMinutes");
        });
        assertThat(requests.findById(request.getId()))
                .hasValueSatisfying(r -> assertThat(r.getEscalatedAt()).isNotNull());
    }

    @Test
    void requestTakenInChargeMeanwhileIsNotEscalated() {
        var scheduled = maintenance.createRequest("AST-002", "Clavier HS");
        maintenance.scheduleIntervention(scheduled.getId(), Instant.now().plusSeconds(3600));
        var cancelled = maintenance.createRequest("AST-003", "Souris HS");
        var intervention = maintenance.scheduleIntervention(cancelled.getId(), Instant.now().plusSeconds(3600));
        maintenance.updateInterventionStatus(intervention.getId(), InterventionStatus.CANCELLED);
        EVENTS.clear();

        assertThat(escalation.escalateIfUnhandled(scheduled.getId())).isFalse();
        assertThat(escalation.escalateIfUnhandled(cancelled.getId())).isFalse();
        assertThat(escalation.escalateIfUnhandled("inconnue")).isFalse();
        assertThat(EVENTS).isEmpty();
    }
}
