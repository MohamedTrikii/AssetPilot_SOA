package com.assetpilot.asset_service.events;

/** Types (routing keys) des événements publiés ou consommés par l'Asset Service. */
public final class EventTypes {

    /** Publiés par l'Asset Service. */
    public static final String EQUIPMENT_CREATED = "asset.equipment.created";
    public static final String EQUIPMENT_ASSIGNED = "asset.equipment.assigned";
    public static final String EQUIPMENT_RETURNED = "asset.equipment.returned";
    public static final String WARRANTY_RENEWED = "asset.warranty.renewed";
    /** Garantie active qui expire bientôt (tâche planifiée, US-072) */
    public static final String WARRANTY_EXPIRING = "asset.warranty.expiring";

    /** Consommés : fin de maintenance publiée par le Maintenance Service. */
    public static final String INTERVENTION_COMPLETED = "maintenance.intervention.completed";
    public static final String INTERVENTION_CANCELLED = "maintenance.intervention.cancelled";

    private EventTypes() {
    }
}
