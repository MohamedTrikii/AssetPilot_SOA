package com.assetpilot.asset_service.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.client.NotificationGrpcClient;
import com.assetpilot.asset_service.domain.Assignment;
import com.assetpilot.asset_service.domain.AssignmentStatus;
import com.assetpilot.asset_service.domain.Employee;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.repository.AssignmentRepository;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import com.assetpilot.asset_service.service.InterventionMessagingService.Caller;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

/** Fil d'une intervention (US-069) : seuls le service IT et le détenteur de l'équipement y accèdent. */
class InterventionMessagingServiceTest {

    final MaintenanceGrpcClient maintenance = mock(MaintenanceGrpcClient.class);
    final NotificationGrpcClient notifications = mock(NotificationGrpcClient.class);
    final EquipmentRepository equipments = mock(EquipmentRepository.class);
    final AssignmentRepository assignments = mock(AssignmentRepository.class);
    final InterventionMessagingService service =
            new InterventionMessagingService(maintenance, notifications, equipments, assignments);

    @BeforeEach
    void interventionOnAnEquipmentHeldByEmployee1() {
        InterventionInfo intervention = mock(InterventionInfo.class);
        when(intervention.id()).thenReturn("INT-1");
        when(intervention.assetTag()).thenReturn("AST-001");
        when(maintenance.getIntervention("INT-1")).thenReturn(intervention);

        Equipment equipment = mock(Equipment.class);
        when(equipment.getId()).thenReturn(10L);
        when(equipments.findByAssetTag("AST-001")).thenReturn(Optional.of(equipment));
        Employee employee = mock(Employee.class);
        when(employee.getId()).thenReturn(1L);
        when(employee.getFullName()).thenReturn("Amine Gharbi");
        Assignment assignment = mock(Assignment.class);
        when(assignment.getEmployee()).thenReturn(employee);
        when(assignments.search(null, 10L, AssignmentStatus.ACTIVE)).thenReturn(List.of(assignment));
    }

    @Test
    void theHolderWritesToTheItService() {
        service.send("INT-1", " Toujours en panne ", new Caller(false, 1L, null));

        verify(notifications).sendMessage("INT-1", "AST-001", "employee:1", "Amine Gharbi", "Toujours en panne",
                "it-service");
    }

    @Test
    void theItServiceWritesToTheHolder() {
        service.send("INT-1", "Nous passons demain", new Caller(true, null, "it.agent"));

        verify(notifications).sendMessage("INT-1", "AST-001", "it-service", "it.agent", "Nous passons demain",
                "employee:1");
    }

    @Test
    void anotherEmployeeCanNeitherReadNorWrite() {
        Caller other = new Caller(false, 2L, "sarra.bensalah");

        assertThatThrownBy(() -> service.list("INT-1", other)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("403");
        assertThatThrownBy(() -> service.send("INT-1", "Bonjour", other)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(notifications);
    }
}
