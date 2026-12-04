package com.assetpilot.reporting.projection;

import com.assetpilot.reporting.events.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/**
 * Applique un événement métier aux read models. Même code pour le flux RabbitMQ et pour le replay
 * du journal d'audit : c'est ce qui garantit qu'une reconstruction redonne le même tableau de bord.
 * Idempotent : un eventId déjà projeté est ignoré.
 */
@Service
public class Projector {

    private static final Logger log = LoggerFactory.getLogger(Projector.class);

    private final EquipmentStatsRepository equipments;
    private final MaintenanceRequestRepository requests;
    private final WarrantyStatusRepository warranties;
    private final LicenseUsageRepository licenses;
    private final ProcessedEventRepository processed;
    private final ProjectionStatusRepository status;
    private final Clock clock = Clock.systemUTC();

    public Projector(EquipmentStatsRepository equipments, MaintenanceRequestRepository requests,
                     WarrantyStatusRepository warranties, LicenseUsageRepository licenses,
                     ProcessedEventRepository processed, ProjectionStatusRepository status) {
        this.equipments = equipments;
        this.requests = requests;
        this.warranties = warranties;
        this.licenses = licenses;
        this.processed = processed;
        this.status = status;
    }

    /** @return true si l'événement a été projeté, false s'il l'était déjà ou ne concerne aucun read model */
    @Transactional
    public boolean apply(DomainEvent event) {
        if (event.eventId() == null || event.type() == null) {
            return false;
        }
        if (processed.existsById(event.eventId())) {
            return false;
        }
        Instant at = event.occurredAt() != null ? event.occurredAt() : clock.instant();
        boolean projected = switch (event.type()) {
            case "asset.equipment.created" -> created(event, at);
            case "asset.equipment.assigned" -> assigned(event, at);
            case "asset.equipment.returned" -> returned(event, at);
            case "asset.warranty.renewed", "asset.warranty.expiring" -> warranty(event, at);
            case "maintenance.request.created" -> requestCreated(event, at);
            case "maintenance.intervention.scheduled" -> scheduled(event, at);
            case "maintenance.intervention.status-changed",
                 "maintenance.intervention.completed",
                 "maintenance.intervention.cancelled" -> statusChanged(event, at);
            case "maintenance.request.escalated" -> escalated(event);
            case "license.assigned", "license.released", "license.expiring", "license.renewed" -> license(event, at);
            default -> false;
        };
        processed.save(new ProcessedEvent(event.eventId(), clock.instant()));
        if (projected) {
            status.findById(ProjectionStatus.ID).orElseThrow().applied(at);
        } else {
            log.debug("Événement sans projection : {}", event.type());
        }
        return projected;
    }

    /** Équipement ajouté au parc : il est compté même s'il n'a encore été ni affecté ni en panne. */
    private boolean created(DomainEvent e, Instant at) {
        EquipmentStats stats = equipment(e);
        if (stats == null) return false;
        stats.rename(e.text("equipmentName"));
        stats.touch(at);
        return true;
    }

    private boolean assigned(DomainEvent e, Instant at) {
        EquipmentStats stats = equipment(e);
        if (stats == null) return false;
        stats.rename(e.text("equipmentName"));
        stats.assignTo(e.number("employeeId"), e.text("employeeName"));
        stats.touch(at);
        return true;
    }

    private boolean returned(DomainEvent e, Instant at) {
        EquipmentStats stats = equipment(e);
        if (stats == null) return false;
        stats.rename(e.text("equipmentName"));
        stats.returnedBy(e.number("employeeId"));
        stats.touch(at);
        return true;
    }

    private boolean warranty(DomainEvent e, Instant at) {
        String assetId = e.text("assetId");
        if (assetId == null) return false;
        WarrantyStatus w = warranties.findById(assetId).orElseGet(() -> warranties.save(new WarrantyStatus(assetId)));
        w.update(e.text("equipmentName"), e.text("contractNumber"), e.text("provider"), e.text("coverageType"), e.date("endDate"));
        EquipmentStats stats = equipment(e);
        stats.rename(e.text("equipmentName"));
        stats.touch(at);
        return true;
    }

    private boolean requestCreated(DomainEvent e, Instant at) {
        String id = e.text("maintenanceRequestId");
        if (id == null) return false;
        request(id).created(e.text("assetId"), at);
        EquipmentStats stats = equipment(e);
        if (stats != null) {
            stats.failureDeclared();
            stats.touch(at);
        }
        return true;
    }

    private boolean scheduled(DomainEvent e, Instant at) {
        String id = e.text("maintenanceRequestId");
        if (id == null) return false;
        request(id).scheduled(e.text("assetId"), at);
        touch(e, at);
        return true;
    }

    private boolean statusChanged(DomainEvent e, Instant at) {
        String id = e.text("maintenanceRequestId");
        MaintenanceRequestView.Status target = parseStatus(e.text("status"), e.type());
        if (id == null || target == null) return false;
        MaintenanceRequestView request = request(id);
        boolean newlyCompleted = target == MaintenanceRequestView.Status.COMPLETED
                && request.getStatus() != MaintenanceRequestView.Status.COMPLETED;
        request.statusChanged(target, at);
        EquipmentStats stats = equipment(e);
        if (stats != null) {
            if (newlyCompleted) stats.interventionCompleted();
            stats.touch(at);
        }
        return true;
    }

    private boolean escalated(DomainEvent e) {
        String id = e.text("maintenanceRequestId");
        if (id == null) return false;
        request(id).escalate();
        return true;
    }

    private boolean license(DomainEvent e, Instant at) {
        String id = e.text("licenseId");
        if (id == null) return false;
        String product = e.text("productName");
        LicenseUsage usage = licenses.findById(id)
                .orElseGet(() -> licenses.save(new LicenseUsage(id, product != null ? product : id)));
        usage.update(product, e.number("seatsTotal"), e.number("seatsUsed"), e.date("expiresOn"), at);
        return true;
    }

    private void touch(DomainEvent e, Instant at) {
        EquipmentStats stats = equipment(e);
        if (stats != null) stats.touch(at);
    }

    private EquipmentStats equipment(DomainEvent e) {
        String assetId = e.text("assetId");
        if (assetId == null) return null;
        return equipments.findById(assetId).orElseGet(() -> equipments.save(new EquipmentStats(assetId)));
    }

    private MaintenanceRequestView request(String id) {
        return requests.findById(id).orElseGet(() -> requests.save(new MaintenanceRequestView(id)));
    }

    private static MaintenanceRequestView.Status parseStatus(String status, String type) {
        if (status == null) {
            if (type.endsWith(".completed")) return MaintenanceRequestView.Status.COMPLETED;
            if (type.endsWith(".cancelled")) return MaintenanceRequestView.Status.CANCELLED;
            return null;
        }
        try {
            return MaintenanceRequestView.Status.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Vide tous les read models avant une reconstruction (même transaction que rien d'autre). */
    @Transactional
    public void clearAll() {
        equipments.deleteAllInBatch();
        requests.deleteAllInBatch();
        warranties.deleteAllInBatch();
        licenses.deleteAllInBatch();
        processed.deleteAllInBatch();
        status.findById(ProjectionStatus.ID).orElseThrow().reset();
    }

    @Transactional
    public void markRebuilt(long events) {
        status.findById(ProjectionStatus.ID).orElseThrow().rebuilt(clock.instant(), events);
    }
}
