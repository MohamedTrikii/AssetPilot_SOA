package com.assetpilot.asset_service.resilience;

import com.assetpilot.asset_service.exception.RemoteServiceException;
import org.springframework.http.HttpStatus;

import java.util.function.Predicate;

/**
 * Distingue les pannes techniques transitoires (service injoignable, délai dépassé)
 * des erreurs métier renvoyées par un service distant (garantie introuvable, requête invalide...).
 * <p>
 * Seules les pannes transitoires sont rejouées par le retry et comptées comme échecs
 * par le circuit breaker : un SOAP Fault WARRANTY_NOT_FOUND ou un statut gRPC NOT_FOUND
 * prouve au contraire que le service distant fonctionne.
 * <p>
 * Référencé dans application.properties (record-failure-predicate, retry-exception-predicate).
 */
public class TransientRemoteFailure implements Predicate<Throwable> {

    @Override
    public boolean test(Throwable throwable) {
        return throwable instanceof RemoteServiceException remote && isTransient(remote.getStatus());
    }

    static boolean isTransient(HttpStatus status) {
        return status == HttpStatus.SERVICE_UNAVAILABLE || status == HttpStatus.GATEWAY_TIMEOUT;
    }
}
