package com.assetpilot.asset_service.events;

import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import com.assetpilot.asset_service.dto.AssignmentDtos.AssignmentRequest;
import com.assetpilot.asset_service.dto.AssignmentDtos.ReturnAssignmentRequest;
import com.assetpilot.asset_service.dto.EmployeeDtos.EmployeeRequest;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentRequest;
import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import com.assetpilot.asset_service.service.AssignmentService;
import com.assetpilot.asset_service.service.EmployeeService;
import com.assetpilot.asset_service.service.EquipmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Événements d'affectation publiés par l'Asset Service, et fin de maintenance reçue du
 * Maintenance Service (US-042).
 */
@SpringBootTest(properties = "assetpilot.seed-data=false")
@DirtiesContext
class AssetEventsTest {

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
    RecordingEventPublisher recorder;

    @Autowired
    AssignmentService assignmentService;

    @Autowired
    EquipmentService equipmentService;

    @Autowired
    EmployeeService employeeService;

    @Autowired
    EquipmentRepository equipmentRepository;

    @Autowired
    MaintenanceEventHandler maintenanceEventHandler;

    @BeforeEach
    void reset() {
        recorder.events.clear();
    }

    private Equipment newEquipment() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return equipmentService.create(new EquipmentRequest("T-" + suffix, "Laptop " + suffix,
                EquipmentType.LAPTOP, "Dell", "Latitude", "SN-" + suffix, null, null));
    }

    private Employee newEmployee() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return employeeService.create(new EmployeeRequest("Sami", "Ben Ali", suffix + "@assetpilot.tn",
                "IT", "Développeur"));
    }

    @Test
    void creatingEquipmentPublishesItForTheDashboardAndAudit() {
        Equipment equipment = newEquipment();

        assertThat(recorder.events).extracting(DomainEvent::type).containsExactly(EventTypes.EQUIPMENT_CREATED);
        assertThat(recorder.events.get(0).data()).containsAllEntriesOf(Map.of(
                "equipmentId", equipment.getId(),
                "assetId", equipment.getAssetTag(),
                "equipmentName", equipment.getName(),
                "type", "LAPTOP",
                "status", "AVAILABLE"));
    }

    @Test
    void assignmentAndReturnPublishEventsWithEmployeeAndEquipment() {
        Equipment equipment = newEquipment();
        Employee employee = newEmployee();
        recorder.events.clear();

        var assignment = assignmentService.create(new AssignmentRequest(equipment.getId(), employee.getId(), null, null));
        assignmentService.returnEquipment(assignment.getId(), new ReturnAssignmentRequest(null, null));

        assertThat(recorder.events).extracting(DomainEvent::type)
                .containsExactly(EventTypes.EQUIPMENT_ASSIGNED, EventTypes.EQUIPMENT_RETURNED);
        assertThat(recorder.events).allSatisfy(event -> {
            assertThat(event.source()).isEqualTo("asset-service");
            assertThat(event.eventId()).isNotBlank();
            assertThat(event.data()).containsAllEntriesOf(Map.of(
                    "assignmentId", assignment.getId(),
                    "equipmentId", equipment.getId(),
                    "assetId", equipment.getAssetTag(),
                    "equipmentName", equipment.getName(),
                    "employeeId", employee.getId(),
                    "employeeName", "Sami Ben Ali"));
        });
    }

    @Test
    void rejectedAssignmentPublishesNothing() {
        Equipment equipment = newEquipment();
        Employee employee = newEmployee();
        assignmentService.create(new AssignmentRequest(equipment.getId(), employee.getId(), null, null));
        recorder.events.clear();

        assertThatThrownBy(() -> assignmentService.create(
                new AssignmentRequest(equipment.getId(), employee.getId(), null, null)))
                .isInstanceOf(BusinessRuleException.class);

        assertThat(recorder.events).isEmpty();
    }

    @Test
    void completedInterventionReleasesTheEquipmentEvenWithoutTheRestCall() {
        Equipment available = newEquipment();
        Equipment assigned = newEquipment();
        assignmentService.create(new AssignmentRequest(assigned.getId(), newEmployee().getId(), null, null));
        equipmentService.markInMaintenance(available.getId());
        equipmentService.markInMaintenance(assigned.getId());

        DomainEvent completed = maintenanceEvent(EventTypes.INTERVENTION_COMPLETED, available.getAssetTag());
        maintenanceEventHandler.handle(completed);
        maintenanceEventHandler.handle(completed); // redélivrance : sans effet
        maintenanceEventHandler.handle(maintenanceEvent(EventTypes.INTERVENTION_CANCELLED, assigned.getAssetTag()));

        assertThat(equipmentRepository.findById(available.getId())).get()
                .extracting(Equipment::getStatus).isEqualTo(EquipmentStatus.AVAILABLE);
        assertThat(equipmentRepository.findById(assigned.getId())).get()
                .extracting(Equipment::getStatus).isEqualTo(EquipmentStatus.ASSIGNED);
    }

    @Test
    void otherOrIncompleteMaintenanceEvents() {
        Equipment equipment = newEquipment();
        equipmentService.markInMaintenance(equipment.getId());

        maintenanceEventHandler.handle(maintenanceEvent("maintenance.intervention.status-changed",
                equipment.getAssetTag()));
        assertThat(equipmentRepository.findById(equipment.getId())).get()
                .extracting(Equipment::getStatus).isEqualTo(EquipmentStatus.IN_MAINTENANCE);

        // Équipement inconnu : rien à faire, pas d'erreur
        maintenanceEventHandler.handle(maintenanceEvent(EventTypes.INTERVENTION_COMPLETED, "INCONNU"));

        assertThatThrownBy(() -> maintenanceEventHandler.handle(new DomainEvent("e1",
                EventTypes.INTERVENTION_COMPLETED, "maintenance-service", Instant.now(), Map.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DomainEvent maintenanceEvent(String type, String assetTag) {
        return new DomainEvent(UUID.randomUUID().toString(), type, "maintenance-service", Instant.now(),
                Map.of("interventionId", "INT-1", "assetId", assetTag, "status", "COMPLETED"));
    }
}
