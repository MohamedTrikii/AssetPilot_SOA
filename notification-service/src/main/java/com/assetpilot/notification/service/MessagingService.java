package com.assetpilot.notification.service;

import com.assetpilot.notification.model.InterventionMessageEntity;
import com.assetpilot.notification.model.NotificationCategory;
import com.assetpilot.notification.model.NotificationEntity;
import com.assetpilot.notification.repository.InterventionMessageRepository;
import com.assetpilot.notification.repository.NotificationRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Messagerie attachée aux interventions (US-069). Chaque message notifie l'autre partie : la
 * notification part dans la cloche et, en temps réel, dans le flux gRPC du destinataire.
 */
@Service
public class MessagingService {

    /** Type d'événement des notifications de message : le front-end renvoie vers l'intervention */
    public static final String MESSAGE_EVENT_TYPE = "maintenance.intervention.message";
    static final int MAX_BODY = 2000;
    private static final int PREVIEW = 200;

    private static final Logger log = LoggerFactory.getLogger(MessagingService.class);

    private final InterventionMessageRepository messages;
    private final NotificationRepository notifications;
    private final NotificationStreamPublisher streamPublisher;

    public MessagingService(InterventionMessageRepository messages, NotificationRepository notifications,
                            NotificationStreamPublisher streamPublisher) {
        this.messages = messages;
        this.notifications = notifications;
        this.streamPublisher = streamPublisher;
    }

    @Transactional
    public InterventionMessageEntity send(String interventionId, String assetId, String author, String authorName,
                                          String body, String notify) {
        String thread = requireIntervention(interventionId);
        NotificationService.requireRecipient(author);
        String text = body == null ? "" : body.strip();
        if (text.isEmpty()) {
            throw NotificationException.invalidArgument("body est obligatoire");
        }
        if (text.length() > MAX_BODY) {
            throw NotificationException.invalidArgument("body dépasse " + MAX_BODY + " caractères");
        }
        String name = isBlank(authorName) ? author : truncate(authorName.strip(), 120);
        String asset = isBlank(assetId) ? null : truncate(assetId.strip(), 64);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        InterventionMessageEntity message = messages.save(new InterventionMessageEntity(
                UUID.randomUUID().toString(), thread, asset, author, name, text, now));

        if (!isBlank(notify) && !notify.equals(author)) {
            NotificationService.requireRecipient(notify);
            NotificationEntity notification = notifications.save(new NotificationEntity(
                    UUID.randomUUID().toString(), notify, NotificationCategory.MESSAGE, message.getId(),
                    MESSAGE_EVENT_TYPE, truncate("Nouveau message · intervention " + thread, 120),
                    truncate(name + " : " + text, PREVIEW), asset, thread, now));
            afterCommit(() -> streamPublisher.publish(notification));
        }
        log.info("Message {} ajouté au fil de l'intervention {} par {}", message.getId(), thread, author);
        return message;
    }

    @Transactional(readOnly = true)
    public List<InterventionMessageEntity> list(String interventionId, int limit) {
        String thread = requireIntervention(interventionId);
        int size = limit <= 0 ? 100 : Math.min(limit, 200);
        return messages.findByInterventionIdOrderByCreatedAtAscIdAsc(thread, PageRequest.of(0, size));
    }

    private static String requireIntervention(String interventionId) {
        if (isBlank(interventionId)) {
            throw NotificationException.invalidArgument("intervention_id est obligatoire");
        }
        String id = interventionId.strip();
        if (id.length() > 64) {
            throw NotificationException.invalidArgument("intervention_id trop long");
        }
        return id;
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
