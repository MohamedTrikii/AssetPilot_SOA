package com.assetpilot.gateway.security;

/** Rôles du realm Keycloak {@code assetpilot}. */
public final class Roles {

    /** Employé : consulte le parc et déclare des pannes. */
    public static final String EMPLOYEE = "EMPLOYEE";
    /** Agent du service IT : gère équipements, affectations et interventions. */
    public static final String IT_AGENT = "IT_AGENT";
    /** Administrateur : tous les droits, dont les suppressions. */
    public static final String ADMIN = "ADMIN";

    private Roles() {
    }
}
