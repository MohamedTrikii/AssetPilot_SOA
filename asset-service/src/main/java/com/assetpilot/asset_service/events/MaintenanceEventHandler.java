package com.assetpilot.asset_service.events;

import com.assetpilot.asset_service.service.EquipmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fin de maintenance reçue de façon asynchrone (US-042) : l'équipement quitte IN_MAINTENANCE
 * (ASSIGNED s'il a une affectation active, sinon AVAILABLE), même si l'intervention a été clôturée
 * directement sur le Maintenance Service sans passer par l'Asset Service.
 * Le traitement est idempotent : un équipement qui n'est plus en maintenance n'est pas modifié.
 */
@Component
public class MaintenanceEventHandler {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceEventHandler.class);

    private final EquipmentService equipmentService;

    public MaintenanceEventHandler(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    /**
     * @throws IllegalArgumentException si l'événement est incomplet (il ne sera jamais traitable)
     */
    public void handle(DomainEvent event) {
        if (!EventTypes.INTERVENTION_COMPLETED.equals(event.type())
                && !EventTypes.INTERVENTION_CANCELLED.equals(event.type())) {
            log.debug("Événement {} ignoré", event.type());
            return;
        }
        String assetTag = event.text("assetId");
        if (assetTag == null) {
            throw new IllegalArgumentException("Événement " + event.eventId() + " sans data.assetId");
        }
        equipmentService.releaseFromMaintenance(assetTag);
        log.info("Événement {} ({}) : fin de maintenance de {} prise en compte",
                event.type(), event.eventId(), assetTag);
    }
}
