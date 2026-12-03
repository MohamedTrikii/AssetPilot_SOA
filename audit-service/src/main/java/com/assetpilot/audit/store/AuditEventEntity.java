package com.assetpilot.audit.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/**
 * Une entrée du journal d'audit. {@link Immutable} : Hibernate n'émet jamais d'UPDATE ; la base
 * refuse de toute façon UPDATE et DELETE (trigger « ajout seul »).
 */
@Entity
@Immutable
@Table(name = "audit_events")
public class AuditEventEntity {

    @Id
    private long sequence;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 120)
    private String eventType;

    @Column(nullable = false, length = 80)
    private String source;

    @Column(length = 120)
    private String actor;

    @Column(length = 120)
    private String subject;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "previous_hash", nullable = false, length = 64)
    private String previousHash;

    @Column(nullable = false, length = 64)
    private String hash;

    protected AuditEventEntity() {
    }

    AuditEventEntity(AuditRecord record, String hash) {
        this.sequence = record.sequence();
        this.eventId = record.eventId();
        this.eventType = record.eventType();
        this.source = record.source();
        this.actor = record.actor();
        this.subject = record.subject();
        this.occurredAt = record.occurredAt();
        this.recordedAt = record.recordedAt();
        this.payload = record.payload();
        this.previousHash = record.previousHash();
        this.hash = hash;
    }

    /** Contenu haché de l'entrée, tel qu'il est stocké. */
    public AuditRecord toRecord() {
        return new AuditRecord(sequence, eventId, eventType, source, actor, subject,
                occurredAt, recordedAt, payload, previousHash);
    }

    public long getSequence() {
        return sequence;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getSource() {
        return source;
    }

    public String getActor() {
        return actor;
    }

    public String getSubject() {
        return subject;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public String getPayload() {
        return payload;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public String getHash() {
        return hash;
    }
}
