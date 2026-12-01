package com.assetpilot.notification.events;

/** Types (routing keys) des événements consommés. Contrat décrit dans docs/events/README.md. */
public final class EventTypes {

    public static final String REQUEST_CREATED = "maintenance.request.created";
    public static final String INTERVENTION_SCHEDULED = "maintenance.intervention.scheduled";
    public static final String INTERVENTION_STATUS_CHANGED = "maintenance.intervention.status-changed";
    public static final String INTERVENTION_COMPLETED = "maintenance.intervention.completed";
    public static final String INTERVENTION_CANCELLED = "maintenance.intervention.cancelled";
    /** Demande restée sans prise en charge au-delà du délai d'escalade (US-071) */
    public static final String REQUEST_ESCALATED = "maintenance.request.escalated";

    public static final String EQUIPMENT_ASSIGNED = "asset.equipment.assigned";
    public static final String EQUIPMENT_RETURNED = "asset.equipment.returned";
    public static final String WARRANTY_RENEWED = "asset.warranty.renewed";
    /** Garantie qui expire bientôt, détectée par la tâche planifiée de l'Asset Service (US-072) */
    public static final String WARRANTY_EXPIRING = "asset.warranty.expiring";

    private EventTypes() {
    }
}
