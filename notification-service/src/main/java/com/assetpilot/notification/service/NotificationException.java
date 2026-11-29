package com.assetpilot.notification.service;

/**
 * Exception métier du Notification Service, convertie en statut gRPC (INVALID_ARGUMENT, NOT_FOUND).
 */
public class NotificationException extends RuntimeException {

    public enum Reason {
        INVALID_ARGUMENT,
        NOT_FOUND
    }

    private final Reason reason;

    public NotificationException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public static NotificationException invalidArgument(String message) {
        return new NotificationException(Reason.INVALID_ARGUMENT, message);
    }

    public static NotificationException notFound(String message) {
        return new NotificationException(Reason.NOT_FOUND, message);
    }
}
