package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.WarrantyAlert;
import com.assetpilot.asset_service.dto.MaintenanceDtos.ExpiringWarrantyItem;
import com.assetpilot.asset_service.events.DomainEvent;
import com.assetpilot.asset_service.events.EventPublisher;
import com.assetpilot.asset_service.events.EventTypes;
import com.assetpilot.asset_service.repository.EquipmentRepository;
import com.assetpilot.asset_service.repository.WarrantyAlertRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Alerte d'expiration de garantie (US-072). Chaque jour, appelle l'opération SOAP ListExpiringWarranties
 * et publie {@code asset.warranty.expiring} pour chaque garantie active qui expire dans la fenêtre :
 * le Notification Service prévient le service IT (application et email) et le détenteur de l'équipement.
 * <p>
 * Une seule alerte par garantie et par date de fin (table {@code warranty_alert}) : relancer la tâche ne
 * renvoie rien ; une garantie renouvelée, qui a une nouvelle date de fin, pourra être signalée à nouveau.
 * L'alerte et l'événement sont écrits dans la même transaction (outbox) : ni perte ni doublon.
 */
@Service
public class WarrantyExpiryAlertService {

    private static final Logger log = LoggerFactory.getLogger(WarrantyExpiryAlertService.class);

    private final MaintenanceOrchestrationService orchestration;
    private final WarrantyAlertRepository alerts;
    private final EquipmentRepository equipments;
    private final EventPublisher eventPublisher;
    private final TransactionTemplate transaction;
    private final int days;
    private final boolean enabled;
    private final Clock clock;

    @Autowired
    public WarrantyExpiryAlertService(MaintenanceOrchestrationService orchestration, WarrantyAlertRepository alerts,
                                      EquipmentRepository equipments, EventPublisher eventPublisher,
                                      TransactionTemplate transaction,
                                      @Value("${assetpilot.warranty-alerts.days:30}") int days,
                                      @Value("${assetpilot.warranty-alerts.enabled:true}") boolean enabled,
                                      @Value("${assetpilot.warranty-alerts.zone:Africa/Tunis}") String zone) {
        this(orchestration, alerts, equipments, eventPublisher, transaction, days, enabled,
                Clock.system(ZoneId.of(zone)));
    }

    WarrantyExpiryAlertService(MaintenanceOrchestrationService orchestration, WarrantyAlertRepository alerts,
                               EquipmentRepository equipments, EventPublisher eventPublisher,
                               TransactionTemplate transaction, int days, boolean enabled, Clock clock) {
        if (days < 1 || days > 365) {
            throw new IllegalArgumentException("assetpilot.warranty-alerts.days doit être compris entre 1 et 365");
        }
        this.orchestration = orchestration;
        this.alerts = alerts;
        this.equipments = equipments;
        this.eventPublisher = eventPublisher;
        this.transaction = transaction;
        this.days = days;
        this.enabled = enabled;
        this.clock = clock;
    }

    /** Tâche planifiée : tous les jours à 8 h par défaut ({@code assetpilot.warranty-alerts.cron}). */
    @Scheduled(cron = "${assetpilot.warranty-alerts.cron:0 0 8 * * *}", zone = "${assetpilot.warranty-alerts.zone:Africa/Tunis}")
    void scheduledRun() {
        if (!enabled) {
            return;
        }
        try {
            sendAlerts();
        } catch (RuntimeException e) {
            // Warranty Service indisponible : la tâche suivante réessaiera, les alertes non envoyées restent dues
            log.warn("Alertes d'expiration de garantie non envoyées : {}", e.getMessage());
        }
    }

    /**
     * Envoie les alertes dues.
     *
     * @return les garanties signalées pendant cet appel (vide si toutes l'avaient déjà été)
     */
    public List<ExpiringWarrantyItem> sendAlerts() {
        LocalDate today = LocalDate.now(clock);
        List<ExpiringWarrantyItem> sent = orchestration.listExpiringWarranties(days).stream()
                .filter(w -> "ACTIVE".equals(w.status()) && w.endDate() != null && !w.endDate().isBefore(today))
                .filter(w -> Boolean.TRUE.equals(transaction.execute(tx -> alertOnce(w, today))))
                .toList();
        log.info("Alertes d'expiration de garantie : {} envoyée(s) (fenêtre {} jours)", sent.size(), days);
        return sent;
    }

    private boolean alertOnce(ExpiringWarrantyItem w, LocalDate today) {
        WarrantyAlert.Key key = new WarrantyAlert.Key(reference(w), w.endDate());
        if (alerts.existsById(key)) {
            return false;
        }
        alerts.save(new WarrantyAlert(key, w.assetId(), Instant.now(clock)));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("assetId", w.assetId());
        equipments.findByAssetTag(w.assetId()).ifPresent(e -> {
            data.put("equipmentId", e.getId());
            data.put("equipmentName", e.getName());
        });
        data.put("warrantyId", w.warrantyId());
        data.put("contractNumber", w.contractNumber());
        data.put("provider", w.provider());
        data.put("coverageType", w.coverageType());
        data.put("endDate", w.endDate().toString());
        data.put("daysLeft", ChronoUnit.DAYS.between(today, w.endDate()));
        eventPublisher.publish(DomainEvent.of(EventTypes.WARRANTY_EXPIRING, data));
        return true;
    }

    private static String reference(ExpiringWarrantyItem w) {
        if (w.warrantyId() != null && !w.warrantyId().isBlank()) {
            return w.warrantyId();
        }
        return w.contractNumber() != null && !w.contractNumber().isBlank() ? w.contractNumber() : w.assetId();
    }
}
