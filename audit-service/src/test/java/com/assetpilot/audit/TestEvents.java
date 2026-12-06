package com.assetpilot.audit;

import com.assetpilot.audit.events.DomainEvent;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Événements de test au format publié par Asset et Maintenance. */
public final class TestEvents {

    private TestEvents() {
    }

    public static DomainEvent requestCreated(String assetId, String requestedBy) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("maintenanceRequestId", 42);
        data.put("assetId", assetId);
        data.put("description", "Écran noir");
        data.put("requestedBy", requestedBy);
        return event("maintenance.request.created", "maintenance-service", data);
    }

    public static DomainEvent equipmentAssigned(String assetId, long employeeId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("assetId", assetId);
        data.put("employeeId", employeeId);
        data.put("equipmentName", "ThinkPad T14");
        return event("asset.equipment.assigned", "asset-service", data);
    }

    public static DomainEvent interventionCompleted(String assetId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("interventionId", 7);
        data.put("assetId", assetId);
        return event("maintenance.intervention.completed", "maintenance-service", data);
    }

    public static DomainEvent event(String type, String source, Map<String, Object> data) {
        return new DomainEvent(UUID.randomUUID().toString(), type, source, Instant.now(), data);
    }

    public static String newAssetId() {
        return "PC-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
