package com.assetpilot.notification.service;

import com.assetpilot.notification.model.NotificationEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Consumer;

/**
 * Diffuse en mémoire les nouvelles notifications aux abonnés de leur destinataire
 * (flux gRPC StreamNotifications).
 */
@Component
public class NotificationStreamPublisher {

    private static final Logger log = LoggerFactory.getLogger(NotificationStreamPublisher.class);

    private final Map<String, Set<Consumer<NotificationEntity>>> subscribers = new ConcurrentHashMap<>();

    /** @return action de désabonnement */
    public Runnable subscribe(String recipient, Consumer<NotificationEntity> listener) {
        subscribers.computeIfAbsent(recipient, r -> new CopyOnWriteArraySet<>()).add(listener);
        return () -> subscribers.computeIfPresent(recipient, (r, set) -> {
            set.remove(listener);
            return set.isEmpty() ? null : set;
        });
    }

    public void publish(NotificationEntity notification) {
        Set<Consumer<NotificationEntity>> listeners = subscribers.get(notification.getRecipient());
        if (listeners == null) {
            return;
        }
        for (Consumer<NotificationEntity> listener : listeners) {
            try {
                listener.accept(notification);
            } catch (RuntimeException e) {
                log.warn("Abonné en erreur pour {} : {}", notification.getRecipient(), e.getMessage());
            }
        }
    }

    public int subscriberCount(String recipient) {
        Set<Consumer<NotificationEntity>> listeners = subscribers.get(recipient);
        return listeners == null ? 0 : listeners.size();
    }
}
