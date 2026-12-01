package com.assetpilot.maintenance.service;

import com.assetpilot.maintenance.events.DomainEvent;
import com.assetpilot.maintenance.events.EventPublisher;
import com.assetpilot.maintenance.events.EventTypes;
import com.assetpilot.maintenance.model.MaintenanceRequestEntity;
import com.assetpilot.maintenance.model.MaintenanceRequestStatus;
import com.assetpilot.maintenance.repository.InterventionRepository;
import com.assetpilot.maintenance.repository.MaintenanceRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Escalade des demandes de maintenance non prises en charge (US-071).
 * <p>
 * Appelée quand le message différé d'une demande arrive à échéance (file RabbitMQ à TTL, voir
 * {@code EscalationConfig}). La demande est escaladée seulement si elle est toujours {@code OPEN} et
 * qu'aucune intervention n'a été planifiée entre-temps (même annulée depuis). Une demande n'est escaladée
 * qu'une fois, même si le message est livré plusieurs fois.
 */
@Service
public class EscalationService {

    private static final Logger log = LoggerFactory.getLogger(EscalationService.class);

    private final MaintenanceRequestRepository requests;
    private final InterventionRepository interventions;
    private final EventPublisher eventPublisher;
    private final Duration delay;

    public EscalationService(MaintenanceRequestRepository requests, InterventionRepository interventions,
                             EventPublisher eventPublisher,
                             @Value("${assetpilot.escalation.delay:30m}") Duration delay) {
        this.requests = requests;
        this.interventions = interventions;
        this.eventPublisher = eventPublisher;
        this.delay = delay;
    }

    /** @return {@code true} si la demande vient d'être escaladée */
    @Transactional
    public boolean escalateIfUnhandled(String maintenanceRequestId) {
        MaintenanceRequestEntity request = requests.findById(maintenanceRequestId).orElse(null);
        if (request == null) {
            log.warn("Escalade ignorée : demande {} introuvable", maintenanceRequestId);
            return false;
        }
        // Prise en charge = au moins une intervention planifiée, même annulée depuis (la demande redevient
        // alors OPEN, mais son statut a changé entre-temps : pas d'escalade)
        if (request.getStatus() != MaintenanceRequestStatus.OPEN || request.getEscalatedAt() != null
                || interventions.existsByMaintenanceRequestId(request.getId())) {
            log.info("Escalade inutile pour la demande {} (statut {}, escaladée le {})",
                    request.getId(), request.getStatus(), request.getEscalatedAt());
            return false;
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        request.markEscalated(now);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("maintenanceRequestId", request.getId());
        data.put("assetId", request.getAssetId());
        data.put("description", request.getDescription());
        data.put("createdAt", request.getCreatedAt().toString());
        data.put("waitedMinutes", Duration.between(request.getCreatedAt(), now).toMinutes());
        data.put("delayMinutes", delay.toMinutes());
        eventPublisher.publish(DomainEvent.of(EventTypes.REQUEST_ESCALATED, data));
        log.info("Demande {} ({}) escaladée : toujours OPEN après {}", request.getId(), request.getAssetId(), delay);
        return true;
    }
}
