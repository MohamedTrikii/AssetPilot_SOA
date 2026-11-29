package com.assetpilot.asset_service.events;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Événement en attente de publication (outbox transactionnelle, US-075). Il est écrit dans la même
 * transaction que la donnée métier : un événement n'est jamais perdu, même si RabbitMQ est arrêté.
 */
@Entity
@Table(name = "outbox_event")
public class OutboxEvent {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 100)
    private String type;

    @Column(nullable = false, length = 100)
    private String source;

    /** Événement complet (DomainEvent) sérialisé en JSON */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    /** Contexte de trace W3C (traceparent) de la requête d'origine, pour garder la trace continue */
    @Column(name = "trace_context", length = 200)
    private String traceContext;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 500)
    private String lastError;

    protected OutboxEvent() {
    }

    public OutboxEvent(String id, String type, String source, String payload, String traceContext, Instant createdAt) {
        this.id = id;
        this.type = type;
        this.source = source;
        this.payload = payload;
        this.traceContext = traceContext;
        this.createdAt = createdAt;
    }

    public void markPublished(Instant at) {
        this.publishedAt = at;
        this.attempts++;
        this.lastError = null;
    }

    public void markFailed(String error) {
        this.attempts++;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 500));
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public String getSource() { return source; }
    public String getPayload() { return payload; }
    public String getTraceContext() { return traceContext; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
}
