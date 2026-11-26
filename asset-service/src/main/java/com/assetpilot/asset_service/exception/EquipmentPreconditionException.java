package com.assetpilot.asset_service.exception;

public class EquipmentPreconditionException extends RuntimeException {

    public enum Reason {
        REQUIRED,
        INVALID,
        FAILED
    }

    private final Reason reason;

    private EquipmentPreconditionException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public static EquipmentPreconditionException required() {
        return new EquipmentPreconditionException(Reason.REQUIRED, "L'en-tête If-Match est obligatoire", null);
    }

    public static EquipmentPreconditionException invalid() {
        return new EquipmentPreconditionException(Reason.INVALID, "L'en-tête If-Match est mal formé", null);
    }

    public static EquipmentPreconditionException failed() {
        return new EquipmentPreconditionException(Reason.FAILED,
                "L'équipement a changé depuis sa dernière lecture", null);
    }

    public static EquipmentPreconditionException failed(Throwable cause) {
        return new EquipmentPreconditionException(Reason.FAILED,
                "L'équipement a été modifié par une écriture concurrente", cause);
    }

    public Reason getReason() {
        return reason;
    }
}
