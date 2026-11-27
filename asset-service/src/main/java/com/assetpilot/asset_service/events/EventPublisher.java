package com.assetpilot.asset_service.events;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publication des événements métier. Une publication ne fait jamais échouer l'opération métier.
 */
public interface EventPublisher {

    void publish(DomainEvent event);

    /** Publie après le commit de la transaction courante : un consommateur ne voit jamais un état annulé. */
    default void publishAfterCommit(DomainEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish(event);
                }
            });
        } else {
            publish(event);
        }
    }
}
