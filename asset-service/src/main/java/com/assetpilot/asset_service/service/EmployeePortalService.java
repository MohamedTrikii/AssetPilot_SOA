package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.domain.Assignment;
import com.assetpilot.asset_service.domain.AssignmentStatus;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.dto.EquipmentDtos.EquipmentResponse;
import com.assetpilot.asset_service.dto.MaintenanceDtos.CreateMaintenanceRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceTicket;
import com.assetpilot.asset_service.dto.PortalDtos.MyEquipment;
import com.assetpilot.asset_service.dto.PortalDtos.MyTicket;
import com.assetpilot.asset_service.repository.AssignmentRepository;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Portail employé (US-070) : ses équipements, la déclaration de panne sur l'un d'eux, ses tickets.
 * Les tickets sont ceux que l'employé a déclarés et ceux qui portent sur ses équipements actuels
 * (par exemple déclarés par le service IT pour lui).
 */
@Service
public class EmployeePortalService {

    private final AssignmentRepository assignments;
    private final EquipmentRepository equipments;
    private final MaintenanceOrchestrationService orchestration;
    private final MaintenanceGrpcClient maintenance;

    public EmployeePortalService(AssignmentRepository assignments, EquipmentRepository equipments,
                                 MaintenanceOrchestrationService orchestration, MaintenanceGrpcClient maintenance) {
        this.assignments = assignments;
        this.equipments = equipments;
        this.orchestration = orchestration;
        this.maintenance = maintenance;
    }

    public static String requester(Long employeeId) {
        return "employee:" + employeeId;
    }

    @Transactional(readOnly = true)
    public List<MyEquipment> myEquipments(Long employeeId) {
        return activeAssignments(employeeId).stream()
                .map(a -> new MyEquipment(a.getId(), a.getAssignedAt(), EquipmentResponse.from(a.getEquipment())))
                .toList();
    }

    /** Un employé ne déclare une panne que sur un équipement qui lui est affecté : sinon 403. */
    public MaintenanceTicket declareBreakdown(Long employeeId, Long equipmentId, CreateMaintenanceRequest request) {
        boolean mine = activeAssignments(employeeId).stream()
                .anyMatch(a -> a.getEquipment().getId().equals(equipmentId));
        if (!mine) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vous ne pouvez déclarer une panne que sur un équipement qui vous est affecté");
        }
        return orchestration.openMaintenance(equipmentId, request, requester(employeeId));
    }

    @Transactional(readOnly = true)
    public List<MyTicket> myTickets(Long employeeId) {
        List<String> myAssets = activeAssignments(employeeId).stream()
                .map(a -> a.getEquipment().getAssetTag()).toList();
        var found = maintenance.listForEmployee(requester(employeeId), myAssets);
        Map<String, Equipment> byTag = equipments.findAllByAssetTagIn(
                        found.stream().map(t -> t.request().assetTag()).distinct().toList())
                .stream().collect(Collectors.toMap(Equipment::getAssetTag, Function.identity()));
        return found.stream().map(t -> {
            Equipment e = byTag.get(t.request().assetTag());
            return new MyTicket(e == null ? null : e.getId(), e == null ? null : e.getName(), t.request(),
                    t.latestIntervention(), requester(employeeId).equals(t.requestedBy()));
        }).toList();
    }

    private List<Assignment> activeAssignments(Long employeeId) {
        return assignments.search(employeeId, null, AssignmentStatus.ACTIVE);
    }
}
