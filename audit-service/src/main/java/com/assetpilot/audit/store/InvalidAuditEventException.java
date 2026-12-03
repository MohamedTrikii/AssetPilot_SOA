package com.assetpilot.audit.store;

/** Événement impossible à journaliser (enveloppe incomplète) : rejeté vers la DLQ sans nouvelle tentative. */
public class InvalidAuditEventException extends RuntimeException {

    public InvalidAuditEventException(String message) {
        super(message);
    }
}
