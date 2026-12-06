package com.assetpilot.reporting;

import com.assetpilot.reporting.events.DomainEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Scénario de démonstration au format des événements réels d'Asset, Maintenance et License. */
public final class TestEvents {

    public static final Instant T0 = Instant.parse("2026-12-01T08:00:00Z");

    private TestEvents() {
    }

    public static DomainEvent event(String type, Instant at, Object... keyValues) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            data.put((String) keyValues[i], keyValues[i + 1]);
        }
        return new DomainEvent(UUID.randomUUID().toString(), type, type.substring(0, type.indexOf('.')) + "-service", at, data);
    }

    /**
     * PC-1 : affecté, 2 pannes (une résolue en 3 h après planification à 1 h, une encore ouverte et escaladée).
     * PC-2 : affecté puis rendu, garantie qui expire dans 10 jours. Une licence 3/5 sièges.
     */
    public static List<DomainEvent> scenario(LocalDate today) {
        return List.of(
                event("asset.equipment.assigned", T0, "assetId", "PC-1", "equipmentName", "ThinkPad T14", "employeeId", 1, "employeeName", "Amira Ben Ali"),
                event("asset.equipment.assigned", T0, "assetId", "PC-2", "equipmentName", "Dell Latitude", "employeeId", 2, "employeeName", "Sami Trabelsi"),
                event("maintenance.request.created", T0.plusSeconds(600), "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-000000000010", "assetId", "PC-1", "description", "Écran noir"),
                event("maintenance.intervention.scheduled", T0.plusSeconds(600 + 3600), "interventionId", 100, "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-000000000010", "assetId", "PC-1"),
                event("maintenance.intervention.status-changed", T0.plusSeconds(600 + 7200), "interventionId", 100, "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-000000000010", "assetId", "PC-1", "previousStatus", "SCHEDULED", "status", "IN_PROGRESS"),
                event("maintenance.intervention.completed", T0.plusSeconds(600 + 10800), "interventionId", 100, "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-000000000010", "assetId", "PC-1", "previousStatus", "IN_PROGRESS", "status", "COMPLETED"),
                event("maintenance.request.created", T0.plusSeconds(86400), "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-000000000011", "assetId", "PC-1", "description", "Clavier"),
                event("maintenance.request.escalated", T0.plusSeconds(86400 + 1800), "maintenanceRequestId", "9b2f4c1e-0000-4000-8000-000000000011", "assetId", "PC-1"),
                event("asset.equipment.returned", T0.plusSeconds(90000), "assetId", "PC-2", "equipmentName", "Dell Latitude", "employeeId", 2),
                event("asset.warranty.renewed", T0.plusSeconds(90100), "assetId", "PC-2", "equipmentName", "Dell Latitude", "contractNumber", "W-2", "provider", "Dell", "coverageType", "STANDARD", "endDate", today.plusDays(10).toString()),
                event("asset.warranty.renewed", T0.plusSeconds(90200), "assetId", "PC-1", "contractNumber", "W-1", "provider", "Lenovo", "coverageType", "PREMIUM", "endDate", today.plusDays(400).toString()),
                event("license.assigned", T0.plusSeconds(90300), "licenseId", "LIC-1", "productName", "Microsoft 365", "seatsTotal", 5, "seatsUsed", 3)
        );
    }
}
