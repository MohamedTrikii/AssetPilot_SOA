package com.assetpilot.asset_service.resilience;

/**
 * Noms des instances Resilience4j (circuit breaker et retry), configurées dans application.properties
 * sous resilience4j.circuitbreaker.instances.* et resilience4j.retry.instances.*.
 */
public final class ResilienceNames {

    /** Appels SOAP vers le Warranty Service. */
    public static final String WARRANTY = "warranty";

    /** Appels gRPC unaires vers le Maintenance Service. */
    public static final String MAINTENANCE = "maintenance";

    private ResilienceNames() {
    }
}
