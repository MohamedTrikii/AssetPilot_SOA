package com.assetpilot.reporting.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Projection : cycle de vie d'une demande de maintenance (panne), base des KPI d'intervention. */
@Entity
@Table(name = "maintenance_requests")
public class MaintenanceRequestView {

    public enum Status { OPEN, SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED;
        boolean closed() { return this == COMPLETED || this == CANCELLED; }
    }

    @Id
    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(name = "asset_id", length = 120)
    private String assetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.OPEN;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(nullable = false)
    private boolean escalated;

    protected MaintenanceRequestView() {
    }

    public MaintenanceRequestView(String requestId) {
        this.requestId = requestId;
    }

    void created(String asset, Instant at) {
        if (asset != null) {
            assetId = asset;
        }
        createdAt = at;
    }

    void scheduled(String asset, Instant at) {
        if (assetId == null) {
            assetId = asset;
        }
        if (scheduledAt == null) {
            scheduledAt = at;
        }
        if (!status.closed()) {
            status = Status.SCHEDULED;
        }
    }

    void statusChanged(Status target, Instant at) {
        status = target;
        if (target.closed()) {
            resolvedAt = at;
        }
    }

    void escalate() {
        escalated = true;
    }

    public String getRequestId() { return requestId; }
    public String getAssetId() { return assetId; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getScheduledAt() { return scheduledAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public boolean isEscalated() { return escalated; }
}
