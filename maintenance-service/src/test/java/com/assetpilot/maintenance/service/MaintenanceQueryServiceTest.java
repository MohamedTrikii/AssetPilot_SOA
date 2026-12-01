package com.assetpilot.maintenance.service;

import com.assetpilot.maintenance.model.InterventionStatus;
import com.assetpilot.maintenance.model.MaintenanceRequestStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-070 : « Mes tickets » = demandes déclarées par l'employé ou portant sur ses équipements. */
@SpringBootTest(properties = {"grpc.server.port=-1", "grpc.server.in-process-name=maintenance-query-test",
        "server.port=0"})
class MaintenanceQueryServiceTest {

    @Autowired
    MaintenanceBusinessService maintenance;

    @Autowired
    MaintenanceQueryService queries;

    static String asset() {
        return "AST-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    void listsRequestsDeclaredByTheEmployeeOrOnTheirEquipmentWithTheLatestIntervention() {
        String mine = asset();
        String other = asset();
        var declared = maintenance.createRequest(other, "Imprimante bloquée", "employee:77");
        var onMyEquipment = maintenance.createRequest(mine, "Écran qui clignote");
        maintenance.createRequest(other, "Pas pour moi", "employee:78");

        var cancelled = maintenance.scheduleIntervention(onMyEquipment.getId(), Instant.now().plusSeconds(3600));
        maintenance.updateInterventionStatus(cancelled.getId(), InterventionStatus.CANCELLED);
        var replanned = maintenance.scheduleIntervention(onMyEquipment.getId(), Instant.now().plusSeconds(1800));

        var found = queries.listForEmployee("employee:77", List.of(mine), 0);

        assertThat(found).extracting(s -> s.request().getId())
                .containsExactly(onMyEquipment.getId(), declared.getId());
        assertThat(found.get(0).request().getStatus()).isEqualTo(MaintenanceRequestStatus.SCHEDULED);
        // L'intervention replanifiée l'emporte sur celle qui a été annulée
        assertThat(found.get(0).latestIntervention().getId()).isEqualTo(replanned.getId());
        assertThat(found.get(1).latestIntervention()).isNull();
        assertThat(found.get(1).request().getRequestedBy()).isEqualTo("employee:77");
    }

    @Test
    void criteriaAreValidated() {
        assertThatThrownBy(() -> queries.listForEmployee(" ", List.of(), 10))
                .isInstanceOf(MaintenanceException.class).hasMessageContaining("obligatoire");
        assertThatThrownBy(() -> queries.listForEmployee("it-service", List.of(), 10))
                .isInstanceOf(MaintenanceException.class).hasMessageContaining("invalide");
        assertThatThrownBy(() -> maintenance.createRequest(asset(), "Test", "admin"))
                .isInstanceOf(MaintenanceException.class).hasMessageContaining("requested_by");
        assertThat(queries.listForEmployee(null, List.of(asset()), 0)).isEmpty();
    }
}
