package com.assetpilot.reporting.projection;

import com.assetpilot.reporting.TestEvents;
import com.assetpilot.reporting.events.DomainEvent;
import com.assetpilot.reporting.graphql.ReportingQueries;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:reporting-projector;DB_CLOSE_DELAY=-1")
class ProjectorTest {

    @Autowired
    Projector projector;

    @Autowired
    ReportingQueries queries;

    @Autowired
    EquipmentStatsRepository equipments;

    @Autowired
    MaintenanceRequestRepository requests;

    private final LocalDate today = LocalDate.now(ZoneId.of("Africa/Tunis"));

    @BeforeEach
    void clean() {
        projector.clearAll();
    }

    @Test
    void scenarioProducesExpectedReadModels() {
        TestEvents.scenario(today).forEach(projector::apply);

        EquipmentStats pc1 = equipments.findById("PC-1").orElseThrow();
        assertThat(pc1.getName()).isEqualTo("ThinkPad T14");
        assertThat(pc1.getHolderName()).isEqualTo("Amira Ben Ali");
        assertThat(pc1.getFailureCount()).isEqualTo(2);
        assertThat(pc1.getCompletedInterventions()).isEqualTo(1);

        EquipmentStats pc2 = equipments.findById("PC-2").orElseThrow();
        assertThat(pc2.getHolderEmployeeId()).isNull();
        assertThat(pc2.getAssignmentCount()).isEqualTo(1);

        ReportingQueries.InterventionKpi kpi = queries.interventionKpi();
        assertThat(kpi.totalRequests()).isEqualTo(2);
        assertThat(kpi.openRequests()).isEqualTo(1);
        assertThat(kpi.completed()).isEqualTo(1);
        assertThat(kpi.escalated()).isEqualTo(1);
        assertThat(kpi.averageMinutesToSchedule()).isEqualTo(60.0);
        assertThat(kpi.averageMinutesToResolve()).isEqualTo(180.0);

        assertThat(queries.expiringWarranties(30)).extracting(ReportingQueries.WarrantyView::assetId).containsExactly("PC-2");
        assertThat(queries.expiringWarranties(30).get(0).daysLeft()).isEqualTo(10);

        ReportingQueries.LicenseView license = queries.licenseUsage().get(0);
        assertThat(license.seatsAvailable()).isEqualTo(2);
        assertThat(license.usageRate()).isEqualTo(0.6);
        assertThat(queries.projectionStatus().getEventsApplied()).isEqualTo(12);
    }

    @Test
    void sameEventIsCountedOnce() {
        DomainEvent created = TestEvents.event("maintenance.request.created", TestEvents.T0,
                "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-00000000001", "assetId", "PC-9");
        assertThat(projector.apply(created)).isTrue();
        assertThat(projector.apply(created)).isFalse();
        assertThat(equipments.findById("PC-9").orElseThrow().getFailureCount()).isEqualTo(1);
    }

    @Test
    void createdEquipmentIsCountedBeforeAnyAssignmentOrFailure() {
        assertThat(projector.apply(TestEvents.event("asset.equipment.created", TestEvents.T0,
                "assetId", "PC-NEW", "equipmentName", "Laptop HP ProBook 450 G10", "type", "LAPTOP"))).isTrue();
        EquipmentStats stats = equipments.findById("PC-NEW").orElseThrow();
        assertThat(stats.getName()).isEqualTo("Laptop HP ProBook 450 G10");
        assertThat(stats.getAssignmentCount()).isZero();
        assertThat(stats.getFailureCount()).isZero();
    }

    @Test
    void unknownTypeIsIgnoredWithoutError() {
        assertThat(projector.apply(TestEvents.event("audit.something", TestEvents.T0, "x", 1))).isFalse();
        assertThat(requests.count()).isZero();
    }

    @Test
    void olderLicenseStateDoesNotOverwriteNewer() {
        List.of(
                TestEvents.event("license.assigned", TestEvents.T0.plusSeconds(60), "licenseId", "L", "productName", "IDE", "seatsTotal", 10, "seatsUsed", 4),
                TestEvents.event("license.assigned", TestEvents.T0, "licenseId", "L", "productName", "IDE", "seatsTotal", 10, "seatsUsed", 3)
        ).forEach(projector::apply);
        assertThat(queries.licenseUsage().get(0).seatsUsed()).isEqualTo(4);
    }
}
