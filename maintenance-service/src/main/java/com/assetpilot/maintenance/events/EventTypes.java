package com.assetpilot.maintenance.events;

/** Types (routing keys) des événements publiés par le Maintenance Service. */
public final class EventTypes {

    public static final String REQUEST_CREATED = "maintenance.request.created";
    public static final String INTERVENTION_SCHEDULED = "maintenance.intervention.scheduled";
    public static final String INTERVENTION_STATUS_CHANGED = "maintenance.intervention.status-changed";
    public static final String INTERVENTION_COMPLETED = "maintenance.intervention.completed";
    public static final String INTERVENTION_CANCELLED = "maintenance.intervention.cancelled";
    /** Demande restée OPEN au-delà du délai d'escalade (US-071) */
    public static final String REQUEST_ESCALATED = "maintenance.request.escalated";

    private EventTypes() {
    }
}
