package com.assetpilot.notification;

import com.assetpilot.notification.events.DomainEvent;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Fabrique d'événements de test, au format publié par Maintenance et Asset. */
public final class TestEvents {

    private static final AtomicLong IDS = new AtomicLong(1000);

    private TestEvents() {
    }

    /** Identifiant d'employé unique : les tests partagent la même base. */
    public static long newEmployeeId() {
        return IDS.incrementAndGet();
    }

    public static String newAssetId() {
        return "AST-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public static DomainEvent event(String type, String source, Object... keyValues) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            data.put((String) keyValues[i], keyValues[i + 1]);
        }
        return new DomainEvent(UUID.randomUUID().toString(), type, source, Instant.now(), data);
    }

    public static DomainEvent requestCreated(String assetId) {
        return event("maintenance.request.created", "maintenance-service",
                "maintenanceRequestId", UUID.randomUUID().toString(), "assetId", assetId,
                "description", "Écran qui clignote");
    }

    public static DomainEvent interventionScheduled(String assetId, String interventionId) {
        return event("maintenance.intervention.scheduled", "maintenance-service",
                "interventionId", interventionId, "maintenanceRequestId", UUID.randomUUID().toString(),
                "assetId", assetId, "scheduledAt", "2026-12-15T08:30:00Z");
    }

    public static DomainEvent interventionCompleted(String assetId, String interventionId) {
        return event("maintenance.intervention.completed", "maintenance-service",
                "interventionId", interventionId, "maintenanceRequestId", UUID.randomUUID().toString(),
                "assetId", assetId, "previousStatus", "IN_PROGRESS", "status", "COMPLETED");
    }

    public static DomainEvent assigned(String assetId, long employeeId) {
        return event("asset.equipment.assigned", "asset-service",
                "assignmentId", 7, "equipmentId", 3, "assetId", assetId,
                "equipmentName", "Laptop Dell Latitude 5440", "employeeId", employeeId,
                "employeeName", "Sami Ben Ali");
    }

    public static DomainEvent returned(String assetId, long employeeId) {
        return event("asset.equipment.returned", "asset-service",
                "assignmentId", 7, "equipmentId", 3, "assetId", assetId,
                "equipmentName", "Laptop Dell Latitude 5440", "employeeId", employeeId,
                "employeeName", "Sami Ben Ali");
    }
}
