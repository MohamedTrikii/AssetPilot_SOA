package com.assetpilot.maintenance.events;

/**
 * Publication des événements métier. Une publication ne fait jamais échouer l'opération métier :
 * l'événement est écrit dans l'outbox, dans la transaction de l'appelant (US-075).
 */
public interface EventPublisher {

    void publish(DomainEvent event);
}
