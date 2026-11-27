package com.assetpilot.maintenance.events;

/**
 * Publication des événements métier. Une publication ne fait jamais échouer l'opération métier :
 * l'appelant publie après le commit de sa transaction.
 */
public interface EventPublisher {

    void publish(DomainEvent event);
}
