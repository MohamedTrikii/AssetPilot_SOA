package com.assetpilot.notification.service;

import com.assetpilot.notification.events.DomainEvent;
import com.assetpilot.notification.events.EventTypes;
import com.assetpilot.notification.model.AssetHolderEntity;
import com.assetpilot.notification.model.NotificationEntity;
import com.assetpilot.notification.model.ProcessedEventEntity;
import com.assetpilot.notification.repository.AssetHolderRepository;
import com.assetpilot.notification.repository.NotificationRepository;
import com.assetpilot.notification.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Création des notifications à partir des événements (consommation idempotente) et consultation.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    static final int DEFAULT_LIMIT = 20;
    static final int MAX_LIMIT = 100;

    private final NotificationRepository notifications;
    private final ProcessedEventRepository processedEvents;
    private final AssetHolderRepository holders;
    private final NotificationRules rules;
    private final NotificationStreamPublisher streamPublisher;
    private final PreferenceService preferences;
    private final EmailNotifier emailNotifier;

    public NotificationService(NotificationRepository notifications, ProcessedEventRepository processedEvents,
                               AssetHolderRepository holders, NotificationRules rules,
                               NotificationStreamPublisher streamPublisher, PreferenceService preferences,
                               EmailNotifier emailNotifier) {
        this.notifications = notifications;
        this.processedEvents = processedEvents;
        this.holders = holders;
        this.rules = rules;
        this.streamPublisher = streamPublisher;
        this.preferences = preferences;
        this.emailNotifier = emailNotifier;
    }

    /**
     * Traite un événement une seule fois : un événement déjà traité (même eventId) est ignoré.
     *
     * @return les notifications créées (vide si l'événement était déjà traité ou ne concerne personne)
     */
    @Transactional
    public List<NotificationEntity> handle(DomainEvent event) {
        if (event == null || isBlank(event.eventId()) || isBlank(event.type())) {
            throw new InvalidEventException("Événement sans eventId ou sans type");
        }
        if (event.eventId().length() > 36 || event.type().length() > 80) {
            throw new InvalidEventException("eventId ou type trop long : " + event.eventId());
        }
        if (processedEvents.existsById(event.eventId())) {
            log.info("Événement {} ({}) déjà traité : ignoré", event.type(), event.eventId());
            return List.of();
        }

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        String assetId = event.text("assetId");
        Optional<AssetHolderEntity> holder = assetId == null ? Optional.empty() : holders.findById(assetId);

        // Canaux choisis par chaque destinataire (US-072) : application et/ou email
        List<NotificationDraft> drafts = rules.draftsFor(event, holder);
        Map<String, RecipientPreferences> prefs = new HashMap<>();
        drafts.forEach(d -> prefs.computeIfAbsent(d.recipient(), preferences::get));

        List<NotificationEntity> created = drafts.stream()
                .filter(d -> prefs.get(d.recipient()).inApp())
                .map(d -> new NotificationEntity(UUID.randomUUID().toString(), d.recipient(), d.category(),
                        event.eventId(), event.type(), d.title(), d.message(), d.assetId(), d.referenceId(), now))
                .toList();
        List<NotificationDraft> emails = drafts.stream().filter(d -> prefs.get(d.recipient()).sendsEmail()).toList();
        notifications.saveAll(created);
        updateHolder(event, holder, now);
        processedEvents.save(new ProcessedEventEntity(event.eventId(), event.type(), now));

        log.info("Événement {} ({}) : {} notification(s) créée(s), {} email(s) à envoyer",
                event.type(), event.eventId(), created.size(), emails.size());
        // Après le commit seulement : un événement rejoué après un rollback n'envoie pas deux fois
        afterCommit(() -> {
            created.forEach(streamPublisher::publish);
            emails.forEach(d -> emailNotifier.send(prefs.get(d.recipient()).emailAddress(), d));
        });
        return created;
    }

    /** Détenteur de l'équipement : enregistré à l'affectation, retiré au retour. */
    private void updateHolder(DomainEvent event, Optional<AssetHolderEntity> holder, Instant now) {
        String assetId = event.text("assetId");
        if (EventTypes.EQUIPMENT_ASSIGNED.equals(event.type())) {
            long employeeId = NotificationRules.requiredNumber(event, "employeeId");
            String employeeName = event.text("employeeName");
            holder.ifPresentOrElse(h -> h.update(employeeId, employeeName, now),
                    () -> holders.save(new AssetHolderEntity(assetId, employeeId, employeeName, now)));
        } else if (EventTypes.EQUIPMENT_RETURNED.equals(event.type())) {
            Long employeeId = event.number("employeeId");
            holder.filter(h -> h.getEmployeeId().equals(employeeId)).ifPresent(holders::delete);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationEntity> list(String recipient, boolean unreadOnly, int limit) {
        requireRecipient(recipient);
        if (limit < 0 || limit > MAX_LIMIT) {
            throw NotificationException.invalidArgument("limit doit être compris entre 1 et " + MAX_LIMIT);
        }
        PageRequest page = PageRequest.of(0, limit == 0 ? DEFAULT_LIMIT : limit);
        return unreadOnly
                ? notifications.findByRecipientAndReadAtIsNullOrderByCreatedAtDescIdDesc(recipient, page)
                : notifications.findByRecipientOrderByCreatedAtDescIdDesc(recipient, page);
    }

    @Transactional(readOnly = true)
    public long countUnread(String recipient) {
        requireRecipient(recipient);
        return notifications.countByRecipientAndReadAtIsNull(recipient);
    }

    @Transactional
    public NotificationEntity markAsRead(String notificationId) {
        return markAsRead(notificationId, null);
    }

    /**
     * @param recipient si non vide, la notification doit appartenir à ce destinataire : sinon NOT_FOUND,
     *                  sans révéler qu'elle existe pour quelqu'un d'autre
     */
    @Transactional
    public NotificationEntity markAsRead(String notificationId, String recipient) {
        if (isBlank(notificationId)) {
            throw NotificationException.invalidArgument("notification_id est obligatoire");
        }
        if (!isBlank(recipient)) {
            requireRecipient(recipient);
        }
        NotificationEntity notification = notifications.findById(notificationId)
                .filter(n -> isBlank(recipient) || n.getRecipient().equals(recipient))
                .orElseThrow(() -> NotificationException.notFound("Notification introuvable : " + notificationId));
        notification.markRead(Instant.now().truncatedTo(ChronoUnit.MILLIS));
        return notification;
    }

    @Transactional
    public int markAllAsRead(String recipient) {
        requireRecipient(recipient);
        return notifications.markAllRead(recipient, Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }

    public static void requireRecipient(String recipient) {
        if (isBlank(recipient)) {
            throw NotificationException.invalidArgument("recipient est obligatoire");
        }
        if (!Recipients.isValid(recipient)) {
            throw NotificationException.invalidArgument(
                    "recipient invalide : " + recipient + " (attendu : it-service ou employee:<id>)");
        }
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

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
