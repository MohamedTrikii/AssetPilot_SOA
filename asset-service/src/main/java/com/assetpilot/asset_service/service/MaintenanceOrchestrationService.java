package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.client.MaintenanceGrpcClient;
import com.assetpilot.asset_service.client.WarrantySoapClient;
import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.dto.EquipmentDtos.WarrantyRegistrationRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.CreateMaintenanceRequest;
import com.assetpilot.asset_service.dto.MaintenanceDtos.ExpiringWarrantyItem;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionInfo;
import com.assetpilot.asset_service.dto.MaintenanceDtos.InterventionState;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceRequestInfo;
import com.assetpilot.asset_service.dto.MaintenanceDtos.MaintenanceTicket;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyCoverage;
import com.assetpilot.asset_service.dto.MaintenanceDtos.WarrantyDetails;
import com.assetpilot.asset_service.events.DomainEvent;
import com.assetpilot.asset_service.events.EventPublisher;
import com.assetpilot.asset_service.events.EventTypes;
import com.assetpilot.asset_service.exception.BusinessRuleException;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Orchestration des appels inter-services :
 * <ol>
 *   <li>Asset → Warranty (SOAP) : vérification de la couverture avant l'intervention ;</li>
 *   <li>Asset → Maintenance (gRPC) : création de la demande et planification de l'intervention.</li>
 * </ol>
 * Les appels distants ne sont pas exécutés dans une transaction base de données.
 */
@Service
public class MaintenanceOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceOrchestrationService.class);

    private final EquipmentService equipmentService;
    private final WarrantySoapClient warrantyClient;
    private final MaintenanceGrpcClient maintenanceClient;
    private final EquipmentRepository equipmentRepository;
    private final EventPublisher eventPublisher;

    public MaintenanceOrchestrationService(EquipmentService equipmentService, WarrantySoapClient warrantyClient,
                                           MaintenanceGrpcClient maintenanceClient,
                                           EquipmentRepository equipmentRepository,
                                           EventPublisher eventPublisher) {
        this.equipmentService = equipmentService;
        this.warrantyClient = warrantyClient;
        this.maintenanceClient = maintenanceClient;
        this.equipmentRepository = equipmentRepository;
        this.eventPublisher = eventPublisher;
    }

    public WarrantyCoverage checkWarranty(Long equipmentId) {
        Equipment equipment = equipmentService.findById(equipmentId);
        return warrantyClient.checkWarranty(equipment.getAssetTag());
    }

    public WarrantyDetails getWarrantyDetails(Long equipmentId) {
        Equipment equipment = equipmentService.findById(equipmentId);
        return warrantyClient.getWarrantyDetails(equipment.getAssetTag());
    }

    /**
     * Enregistre la garantie auprès du Warranty Service lors de la création d'un équipement (US-055).
     * En cas d'indisponibilité du Warranty Service, le repli assure que l'équipement reste créé.
     */
    public WarrantyCoverage registerWarranty(String assetTag, WarrantyRegistrationRequest request) {
        log.info("Enregistrement de la garantie pour l'équipement {}...", assetTag);
        return warrantyClient.registerWarrantyOrFallback(assetTag, request);
    }

    /**
     * Renouvelle la garantie d'un équipement existant et publie l'événement de notification.
     */
    public WarrantyCoverage renewWarranty(Long equipmentId, WarrantyRegistrationRequest request) {
        Equipment equipment = equipmentService.findById(equipmentId);
        return doRenewWarranty(equipment, request);
    }

    public WarrantyCoverage renewWarrantyByAssetTag(String assetTag, WarrantyRegistrationRequest request) {
        Equipment equipment = equipmentService.findByAssetTag(assetTag);
        return doRenewWarranty(equipment, request);
    }

    private WarrantyCoverage doRenewWarranty(Equipment equipment, WarrantyRegistrationRequest request) {
        String assetTag = equipment.getAssetTag();
        log.info("Renouvellement de la garantie pour l'équipement {} (id={})...", assetTag, equipment.getId());

        WarrantyCoverage coverage = warrantyClient.renewWarranty(assetTag, request);

        // Publier l'événement métier pour notifier le service IT et le détenteur
        try {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("assetId", assetTag);
            data.put("equipmentId", equipment.getId());
            data.put("equipmentName", equipment.getName());
            data.put("contractNumber", request.contractNumber());
            data.put("provider", request.provider());
            data.put("startDate", request.startDate() != null ? request.startDate().toString() : null);
            data.put("endDate", request.endDate() != null ? request.endDate().toString() : null);
            data.put("coverageType", request.coverageType());
            eventPublisher.publishAfterCommit(DomainEvent.of(EventTypes.WARRANTY_RENEWED, data));
        } catch (Exception e) {
            log.warn("Impossible de publier l'événement WARRANTY_RENEWED pour {} : {}", assetTag, e.getMessage());
        }

        return coverage;
    }

    // -------------------------------------------------------------------------
    // US-121 : ListExpiringWarranties
    // -------------------------------------------------------------------------

    /**
     * Appelle le SOAP ListExpiringWarranties puis enrichit chaque résultat
     * avec le nom et le type de l'équipement correspondant (lookup par assetTag).
     *
     * @param days fenêtre en jours (1–365, déjà validé par le contrôleur)
     * @return liste triée par date d'expiration croissante
     */
    public List<ExpiringWarrantyItem> listExpiringWarranties(int days) {
        log.info("Appel SOAP ListExpiringWarranties(days={})", days);
        List<ExpiringWarrantyItem> raw = warrantyClient.listExpiringWarranties(days);

        // Collecte les assetTags présents pour un seul aller-retour en base
        List<String> assetTags = raw.stream().map(ExpiringWarrantyItem::assetId).toList();
        Map<String, Equipment> byTag = equipmentRepository.findAllByAssetTagIn(assetTags)
                .stream()
                .collect(java.util.stream.Collectors.toMap(Equipment::getAssetTag, e -> e));

        return raw.stream()
                .map(item -> {
                    Equipment eq = byTag.get(item.assetId());
                    return new ExpiringWarrantyItem(
                            item.assetId(), item.warrantyId(), item.contractNumber(), item.provider(),
                            item.endDate(), item.status(), item.coverageType(), item.slaLevel(),
                            eq != null ? eq.getName() : null,
                            eq != null ? eq.getType().name() : null);
                })
                .sorted(java.util.Comparator.comparing(
                        ExpiringWarrantyItem::endDate,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();
    }

    public MaintenanceTicket openMaintenance(Long equipmentId, CreateMaintenanceRequest request) {
        return openMaintenance(equipmentId, request, null);
    }

    /** @param requestedBy auteur de la demande ("employee:&lt;id&gt;"), {@code null} pour le service IT (US-070) */
    public MaintenanceTicket openMaintenance(Long equipmentId, CreateMaintenanceRequest request, String requestedBy) {
        Equipment equipment = equipmentService.findById(equipmentId);
        if (equipment.getStatus() == EquipmentStatus.RETIRED) {
            throw new BusinessRuleException("L'équipement " + equipment.getAssetTag() + " est retiré du parc");
        }
        String assetTag = equipment.getAssetTag();

        // 1. SOAP : vérification de garantie (retry + circuit breaker ; repli UNKNOWN si le service est indisponible)
        WarrantyCoverage warranty = warrantyClient.checkWarrantyOrFallback(assetTag);
        log.info("Garantie de {} : covered={} status={}", assetTag, warranty.covered(), warranty.status());

        // 2. gRPC unaire : création de la demande de maintenance
        String description = request.description().trim();
        if (!warranty.covered()) {
            description += " [Hors garantie : " + warranty.status() + "]";
        }
        MaintenanceRequestInfo maintenanceRequest = maintenanceClient.createMaintenanceRequest(assetTag, description, requestedBy);

        // 3. gRPC unaire (optionnel) : planification de l'intervention
        InterventionInfo intervention = null;
        if (request.scheduledAt() != null) {
            intervention = maintenanceClient.scheduleIntervention(maintenanceRequest.id(), request.scheduledAt());
            maintenanceRequest = new MaintenanceRequestInfo(maintenanceRequest.id(), maintenanceRequest.assetTag(),
                    maintenanceRequest.description(), maintenanceRequest.createdAt(), "SCHEDULED");
        }

        equipmentService.markInMaintenance(equipmentId);
        return new MaintenanceTicket(equipmentId, assetTag, warranty, maintenanceRequest, intervention);
    }

    public InterventionInfo scheduleIntervention(String maintenanceRequestId, Instant scheduledAt) {
        return maintenanceClient.scheduleIntervention(maintenanceRequestId, scheduledAt);
    }

    public InterventionInfo getIntervention(String interventionId) {
        return maintenanceClient.getIntervention(interventionId);
    }

    public InterventionInfo updateInterventionStatus(String interventionId, InterventionState status) {
        InterventionInfo updated = maintenanceClient.updateInterventionStatus(interventionId, status);
        if (updated.status() == InterventionState.COMPLETED || updated.status() == InterventionState.CANCELLED) {
            equipmentService.releaseFromMaintenance(updated.assetTag());
        }
        return updated;
    }
}
