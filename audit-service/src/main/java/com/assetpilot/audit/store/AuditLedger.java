package com.assetpilot.audit.store;

import com.assetpilot.audit.events.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Event Store du journal d'audit : ajout idempotent, vérification de la chaîne, recherche et replay.
 *
 * <p>L'ajout lit le dernier maillon puis insère le suivant : il est sérialisé ({@code synchronized})
 * et la transaction est validée avant de rendre le verrou. Les contraintes d'unicité de la base
 * (sequence, previous_hash) bloquent malgré tout deux écrivains concurrents.</p>
 */
@Service
public class AuditLedger {

    private static final Logger log = LoggerFactory.getLogger(AuditLedger.class);

    /** Champs de data qui désignent la personne à l'origine de l'action, par ordre de préférence. */
    private static final List<String> ACTOR_KEYS = List.of("actor", "requestedBy", "performedBy", "technician", "employeeId");
    private static final int BATCH = 500;

    private final AuditEventRepository repository;
    private final TransactionTemplate tx;
    private final ObjectMapper canonicalJson;
    private final Clock clock;
    private final Counter appended;
    private final Counter duplicates;

    @Autowired
    public AuditLedger(AuditEventRepository repository, PlatformTransactionManager transactionManager,
                       ObjectMapper objectMapper, MeterRegistry meterRegistry) {
        this(repository, transactionManager, objectMapper, meterRegistry, Clock.systemUTC());
    }

    AuditLedger(AuditEventRepository repository, PlatformTransactionManager transactionManager,
                ObjectMapper objectMapper, MeterRegistry meterRegistry, Clock clock) {
        this.repository = repository;
        this.tx = new TransactionTemplate(transactionManager);
        // JSON canonique : clés triées, pour un payload stable quel que soit l'ordre d'origine
        this.canonicalJson = objectMapper.copy().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
        this.clock = clock;
        this.appended = Counter.builder("audit.events.appended").description("Entrées ajoutées au journal").register(meterRegistry);
        this.duplicates = Counter.builder("audit.events.duplicates").description("Événements déjà journalisés (ignorés)").register(meterRegistry);
    }

    /**
     * Ajoute l'événement en bout de chaîne. Idempotent : un eventId déjà journalisé (redélivrance
     * RabbitMQ) est ignoré et l'entrée existante n'est pas modifiée.
     *
     * @return true si une entrée a été ajoutée
     * @throws InvalidAuditEventException si l'enveloppe est incomplète
     */
    public synchronized boolean append(DomainEvent event) {
        validate(event);
        Boolean added = tx.execute(status -> {
            if (repository.existsByEventId(event.eventId())) {
                return false;
            }
            AuditEventEntity head = repository.findTopByOrderBySequenceDesc().orElse(null);
            AuditRecord record = new AuditRecord(
                    head == null ? 1 : head.getSequence() + 1,
                    event.eventId(),
                    event.type(),
                    event.source(),
                    actorOf(event),
                    event.text("assetId"),
                    HashChain.normalize(event.occurredAt()),
                    HashChain.normalize(clock.instant()),
                    payloadOf(event),
                    head == null ? HashChain.GENESIS : head.getHash());
            repository.saveAndFlush(new AuditEventEntity(record, HashChain.hash(record)));
            return true;
        });
        if (Boolean.TRUE.equals(added)) {
            appended.increment();
            log.debug("Journalisé : {} ({})", event.type(), event.eventId());
            return true;
        }
        duplicates.increment();
        log.info("Événement déjà journalisé, ignoré : {}", event.eventId());
        return false;
    }

    /** Recalcule toute la chaîne depuis la première entrée et s'arrête au premier maillon falsifié. */
    public ChainVerification verifyChain() {
        long checked = 0;
        long expectedSequence = 1;
        String previousHash = HashChain.GENESIS;
        long cursor = 0;
        List<AuditEventEntity> batch;
        do {
            batch = repository.findBySequenceGreaterThanOrderBySequenceAsc(cursor, PageRequest.of(0, BATCH));
            for (AuditEventEntity entry : batch) {
                long seq = entry.getSequence();
                if (seq != expectedSequence) {
                    return ChainVerification.broken(checked, expectedSequence,
                            "Entrée " + expectedSequence + " manquante (supprimée ?)", previousHash);
                }
                if (!entry.getPreviousHash().equals(previousHash)) {
                    return ChainVerification.broken(checked, seq,
                            "Le lien vers l'entrée précédente ne correspond pas", previousHash);
                }
                if (!HashChain.hash(entry.toRecord()).equals(entry.getHash())) {
                    return ChainVerification.broken(checked, seq,
                            "Le contenu de l'entrée a été modifié (hash recalculé différent)", previousHash);
                }
                previousHash = entry.getHash();
                expectedSequence++;
                checked++;
                cursor = seq;
            }
        } while (batch.size() == BATCH);
        return ChainVerification.ok(checked, checked == 0 ? "" : previousHash);
    }

    /** Recherche paginée, dans l'ordre de la chaîne. Les filtres vides sont ignorés. */
    public Page<AuditEventEntity> query(AuditQuery q, int page, int size) {
        Specification<AuditEventEntity> spec = Specification.where(null);
        if (notBlank(q.typePrefix())) {
            spec = spec.and((root, cq, cb) -> cb.like(root.get("eventType"), escapeLike(q.typePrefix()) + "%", '\\'));
        }
        if (notBlank(q.source())) {
            spec = spec.and((root, cq, cb) -> cb.equal(root.get("source"), q.source()));
        }
        if (notBlank(q.actor())) {
            spec = spec.and((root, cq, cb) -> cb.equal(root.get("actor"), q.actor()));
        }
        if (notBlank(q.subject())) {
            spec = spec.and((root, cq, cb) -> cb.equal(root.get("subject"), q.subject()));
        }
        if (q.from() != null) {
            spec = spec.and((root, cq, cb) -> cb.greaterThanOrEqualTo(root.get("occurredAt"), q.from()));
        }
        if (q.to() != null) {
            spec = spec.and((root, cq, cb) -> cb.lessThan(root.get("occurredAt"), q.to()));
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by("sequence"));
        return repository.findAll(spec, pageable);
    }

    /**
     * Rejoue les entrées à partir de {@code fromSequence} (inclus), par lots, dans l'ordre de la chaîne.
     *
     * @param keepGoing interrogé entre deux entrées : false arrête le replay (client parti)
     * @return nombre d'entrées transmises
     */
    public long replay(long fromSequence, List<String> typePrefixes,
                       BooleanSupplier keepGoing, Consumer<AuditEventEntity> sink) {
        long cursor = Math.max(0, fromSequence - 1);
        long sent = 0;
        List<AuditEventEntity> batch;
        do {
            batch = repository.findBySequenceGreaterThanOrderBySequenceAsc(cursor, PageRequest.of(0, BATCH));
            for (AuditEventEntity entry : batch) {
                if (!keepGoing.getAsBoolean()) {
                    return sent;
                }
                cursor = entry.getSequence();
                if (matches(entry.getEventType(), typePrefixes)) {
                    sink.accept(entry);
                    sent++;
                }
            }
        } while (batch.size() == BATCH);
        return sent;
    }

    /** Entrées d'une période (export SOAP), limitées à {@code max} + 1 pour détecter un dépassement. */
    public List<AuditEventEntity> period(Instant from, Instant to, String typePrefix, int max) {
        Page<AuditEventEntity> page = query(new AuditQuery(typePrefix, null, null, null, from, to), 0, max + 1);
        return new ArrayList<>(page.getContent());
    }

    private static boolean matches(String type, List<String> prefixes) {
        return prefixes == null || prefixes.isEmpty() || prefixes.stream().anyMatch(type::startsWith);
    }

    private static void validate(DomainEvent event) {
        if (event == null || !notBlank(event.eventId()) || !notBlank(event.type())
                || !notBlank(event.source()) || event.occurredAt() == null) {
            throw new InvalidAuditEventException("Enveloppe incomplète : eventId, type, source et occurredAt sont obligatoires");
        }
        if (event.eventId().length() > 64 || event.type().length() > 120 || event.source().length() > 80) {
            throw new InvalidAuditEventException("Champ d'enveloppe trop long : " + event.eventId());
        }
    }

    private static String actorOf(DomainEvent event) {
        return ACTOR_KEYS.stream()
                .map(event::text)
                .filter(Objects::nonNull)
                .map(a -> a.length() > 120 ? a.substring(0, 120) : a)
                .findFirst()
                .orElse(null);
    }

    private String payloadOf(DomainEvent event) {
        try {
            return canonicalJson.writeValueAsString(event.data());
        } catch (JsonProcessingException e) {
            throw new InvalidAuditEventException("Données illisibles : " + e.getOriginalMessage());
        }
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
