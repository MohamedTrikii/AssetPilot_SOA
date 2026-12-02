package com.assetpilot.maintenance.service;

import com.assetpilot.maintenance.events.DomainEvent;
import com.assetpilot.maintenance.events.EventPublisher;
import com.assetpilot.maintenance.events.EventTypes;
import com.assetpilot.maintenance.model.InterventionEntity;
import com.assetpilot.maintenance.model.InterventionStatus;
import com.assetpilot.maintenance.model.MaintenanceRequestEntity;
import com.assetpilot.maintenance.model.MaintenanceRequestStatus;
import com.assetpilot.maintenance.repository.InterventionRepository;
import com.assetpilot.maintenance.repository.MaintenanceRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Logique métier : création des demandes, planification et transitions de statut des interventions.
 */
@Service
public class MaintenanceBusinessService {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceBusinessService.class);

    /** Tolérance d'horloge entre services pour la date de planification. */
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(1);

    static final Pattern REQUESTER = Pattern.compile("employee:[1-9][0-9]{0,18}");

    private final MaintenanceRequestRepository requestRepository;
    private final InterventionRepository interventionRepository;
    private final InterventionStatusPublisher publisher;
    private final EventPublisher eventPublisher;

    public MaintenanceBusinessService(MaintenanceRequestRepository requestRepository,
                                      InterventionRepository interventionRepository,
                                      InterventionStatusPublisher publisher,
                                      EventPublisher eventPublisher) {
        this.requestRepository = requestRepository;
        this.interventionRepository = interventionRepository;
        this.publisher = publisher;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public MaintenanceRequestEntity createRequest(String assetId, String description) {
        return createRequest(assetId, description, null);
    }

    /** @param requestedBy auteur de la demande ("employee:<id>"), facultatif (US-070) */
    @Transactional
    public MaintenanceRequestEntity createRequest(String assetId, String description, String requestedBy) {
        if (isBlank(assetId)) {
            throw MaintenanceException.invalidArgument("asset_id est obligatoire");
        }
        if (isBlank(description)) {
            throw MaintenanceException.invalidArgument("description est obligatoire");
        }
        MaintenanceRequestEntity request = new MaintenanceRequestEntity(
                UUID.randomUUID().toString(), assetId.trim(), description.trim(), Instant.now().truncatedTo(ChronoUnit.MILLIS),
                MaintenanceRequestStatus.OPEN);
        if (!isBlank(requestedBy)) {
            if (!REQUESTER.matcher(requestedBy.trim()).matches()) {
                throw MaintenanceException.invalidArgument("requested_by invalide : " + requestedBy
                        + " (attendu : employee:<id>)");
            }
            request.setRequestedBy(requestedBy.trim());
        }
        log.info("Demande de maintenance {} créée pour l'équipement {}", request.getId(), request.getAssetId());
        MaintenanceRequestEntity saved = requestRepository.save(request);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("maintenanceRequestId", saved.getId());
        data.put("assetId", saved.getAssetId());
        data.put("description", saved.getDescription());
        if (saved.getRequestedBy() != null) {
            data.put("requestedBy", saved.getRequestedBy());
        }
        // Outbox (US-075) : écrit dans la transaction, publié sur RabbitMQ après le commit
        eventPublisher.publish(DomainEvent.of(EventTypes.REQUEST_CREATED, data));
        return saved;
    }

    @Transactional
    public InterventionEntity scheduleIntervention(String maintenanceRequestId, Instant scheduledAt) {
        if (isBlank(maintenanceRequestId)) {
            throw MaintenanceException.invalidArgument("maintenance_request_id est obligatoire");
        }
        if (scheduledAt == null) {
            throw MaintenanceException.invalidArgument("scheduled_at est obligatoire");
        }
        if (scheduledAt.isBefore(Instant.now().minus(CLOCK_SKEW))) {
            throw MaintenanceException.invalidArgument("scheduled_at ne peut pas être dans le passé");
        }
        MaintenanceRequestEntity request = requestRepository.findById(maintenanceRequestId)
                .orElseThrow(() -> MaintenanceException.notFound(
                        "Demande de maintenance introuvable : " + maintenanceRequestId));
        if (request.getStatus() != MaintenanceRequestStatus.OPEN) {
            throw MaintenanceException.failedPrecondition(
                    "La demande " + maintenanceRequestId + " n'est pas ouverte (statut : " + request.getStatus() + ")");
        }

        InterventionEntity intervention = new InterventionEntity(
                UUID.randomUUID().toString(), request.getId(), request.getAssetId(), scheduledAt.truncatedTo(ChronoUnit.MILLIS),
                InterventionStatus.SCHEDULED);
        request.setStatus(MaintenanceRequestStatus.SCHEDULED);
        log.info("Intervention {} planifiée le {} pour la demande {}", intervention.getId(), scheduledAt, request.getId());
        InterventionEntity saved = interventionRepository.save(intervention);
        Map<String, Object> data = interventionData(saved);
        data.put("scheduledAt", saved.getScheduledAt().toString());
        eventPublisher.publish(DomainEvent.of(EventTypes.INTERVENTION_SCHEDULED, data));
        return saved;
    }

    @Transactional(readOnly = true)
    public InterventionEntity getIntervention(String interventionId) {
        if (isBlank(interventionId)) {
            throw MaintenanceException.invalidArgument("intervention_id est obligatoire");
        }
        return interventionRepository.findById(interventionId)
                .orElseThrow(() -> MaintenanceException.notFound("Intervention introuvable : " + interventionId));
    }

    @Transactional
    public InterventionEntity updateInterventionStatus(String interventionId, InterventionStatus target) {
        if (target == null) {
            throw MaintenanceException.invalidArgument("status est obligatoire");
        }
        InterventionEntity intervention = getIntervention(interventionId);
        InterventionStatus previous = intervention.getStatus();
        if (!previous.canTransitionTo(target)) {
            throw MaintenanceException.failedPrecondition(
                    "Transition interdite : " + previous + " -> " + target
                            + " (autorisées : " + previous.allowedTransitions() + ")");
        }
        intervention.setStatus(target);

        // Répercussion sur la demande de maintenance associée
        requestRepository.findById(intervention.getMaintenanceRequestId()).ifPresent(request -> {
            if (target == InterventionStatus.COMPLETED) {
                request.setStatus(MaintenanceRequestStatus.RESOLVED);
            } else if (target == InterventionStatus.CANCELLED) {
                // La demande redevient ouverte pour pouvoir être replanifiée
                request.setStatus(MaintenanceRequestStatus.OPEN);
            }
        });

        InterventionStatusChange change = new InterventionStatusChange(
                intervention.getId(), previous, target, Instant.now());
        Map<String, Object> data = interventionData(intervention);
        data.put("previousStatus", previous.name());
        data.put("status", target.name());
        String type = switch (target) {
            case COMPLETED -> EventTypes.INTERVENTION_COMPLETED;
            case CANCELLED -> EventTypes.INTERVENTION_CANCELLED;
            default -> EventTypes.INTERVENTION_STATUS_CHANGED;
        };
        eventPublisher.publish(DomainEvent.of(type, data));
        // Les abonnés au flux gRPC ne voient jamais un état annulé
        afterCommit(() -> publisher.publish(change));
        log.info("Intervention {} : {} -> {}", interventionId, previous, target);
        return intervention;
    }

    private static Map<String, Object> interventionData(InterventionEntity intervention) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("interventionId", intervention.getId());
        data.put("maintenanceRequestId", intervention.getMaintenanceRequestId());
        data.put("assetId", intervention.getAssetId());
        return data;
    }

    /** Exécute l'action après le commit : abonnés et consommateurs ne voient jamais un état annulé. */
    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
