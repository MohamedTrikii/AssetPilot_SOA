package com.assetpilot.notification.service;

/** Événement incomplet ou incohérent : il ne sera jamais traitable, inutile de le retenter. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }
}
