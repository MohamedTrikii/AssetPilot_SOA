package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.client.MaintenanceGrpcClient.RequestWithIntervention;
import com.assetpilot.asset_service.domain.Assignment;
import com.assetpilot.asset_service.domain.AssignmentStatus;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.dto.MaintenanceDtos.CreateMaintenanceRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionState;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceRequestInfo;
import com.assetpilot.asset_service.repository.AssignmentRepository;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** US-070 : portail employé. */
class EmployeePortalServiceTest {

    AssignmentRepository assignments = mock(AssignmentRepository.class);
    EquipmentRepository equipments = mock(EquipmentRepository.class);
    MaintenanceOrchestrationService orchestration = mock(MaintenanceOrchestrationService.class);
    MaintenanceGrpcClient maintenance = mock(MaintenanceGrpcClient.class);
    EmployeePortalService portal = new EmployeePortalService(assignments, equipments, orchestration, maintenance);

    Equipment laptop = mock(Equipment.class);

    @BeforeEach
    void setUp() {
        when(laptop.getId()).thenReturn(1L);
        when(laptop.getAssetTag()).thenReturn("AST-001");
        when(laptop.getName()).thenReturn("Laptop Dell Latitude 5440");
        Assignment assignment = mock(Assignment.class);
        when(assignment.getId()).thenReturn(7L);
        when(assignment.getEquipment()).thenReturn(laptop);
        when(assignments.search(42L, null, AssignmentStatus.ACTIVE)).thenReturn(List.of(assignment));
    }

    @Test
    void employeeDeclaresABreakdownOnlyOnTheirOwnEquipment() {
        var request = new CreateMaintenanceRequest("Écran noir", null);

        portal.declareBreakdown(42L, 1L, request);
        verify(orchestration).openMaintenance(1L, request, "employee:42");

        assertThatThrownBy(() -> portal.declareBreakdown(42L, 2L, request))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> portal.declareBreakdown(43L, 1L, request))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void ticketsComeFromMyRequestsAndMyEquipmentWithTheEquipmentName() {
        var mine = new MaintenanceRequestInfo("REQ-1", "AST-001", "Écran noir", Instant.now(), "SCHEDULED");
        var forMe = new MaintenanceRequestInfo("REQ-2", "AST-001", "Batterie", Instant.now(), "OPEN");
        var intervention = new InterventionInfo("INT-1", "REQ-1", "AST-001", Instant.now(), InterventionState.SCHEDULED);
        when(maintenance.listForEmployee("employee:42", List.of("AST-001"))).thenReturn(List.of(
                new RequestWithIntervention(mine, intervention, "employee:42"),
                new RequestWithIntervention(forMe, null, null)));
        when(equipments.findAllByAssetTagIn(List.of("AST-001"))).thenReturn(List.of(laptop));

        var tickets = portal.myTickets(42L);

        assertThat(tickets).hasSize(2);
        assertThat(tickets.get(0).declaredByMe()).isTrue();
        assertThat(tickets.get(0).latestIntervention().id()).isEqualTo("INT-1");
        assertThat(tickets.get(0).equipmentName()).isEqualTo("Laptop Dell Latitude 5440");
        assertThat(tickets.get(1).declaredByMe()).isFalse();
        assertThat(tickets.get(1).latestIntervention()).isNull();
    }

    @Test
    void myEquipmentsListsActiveAssignments() {
        assertThat(portal.myEquipments(42L)).singleElement().satisfies(e -> {
            assertThat(e.assignmentId()).isEqualTo(7L);
            assertThat(e.equipment().assetTag()).isEqualTo("AST-001");
        });
        assertThat(portal.myEquipments(99L)).isEmpty();
        verifyNoInteractions(maintenance);
    }
}
