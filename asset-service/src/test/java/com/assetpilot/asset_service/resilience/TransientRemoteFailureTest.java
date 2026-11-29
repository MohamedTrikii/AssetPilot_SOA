package com.assetpilot.asset_service.resilience;

import com.assetpilot.asset_service.exception.RemoteServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class TransientRemoteFailureTest {

    private final TransientRemoteFailure predicate = new TransientRemoteFailure();

    private static RemoteServiceException remote(HttpStatus status) {
        return new RemoteServiceException("warranty-service", status, status.name(), "erreur", null);
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = {"SERVICE_UNAVAILABLE", "GATEWAY_TIMEOUT"})
    @DisplayName("Service injoignable ou délai dépassé : panne transitoire (rejouée, comptée par le circuit)")
    void transientFailures(HttpStatus status) {
        assertThat(predicate.test(remote(status))).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = {"NOT_FOUND", "BAD_REQUEST", "CONFLICT", "BAD_GATEWAY"})
    @DisplayName("Erreur métier ou réponse invalide : ni rejouée, ni comptée comme panne")
    void businessErrors(HttpStatus status) {
        assertThat(predicate.test(remote(status))).isFalse();
    }

    @Test
    @DisplayName("Exception hors appel distant : ignorée")
    void otherExceptions() {
        assertThat(predicate.test(new IllegalStateException("bug"))).isFalse();
    }
}
