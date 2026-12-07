package com.assetpilot.reporting.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** État des projections (ligne unique id = 1). */
@Entity
@Table(name = "projection_status")
public class ProjectionStatus {

    public static final int ID = 1;

    @Id
    private int id;

    @Column(name = "events_applied", nullable = false)
    private long eventsApplied;

    @Column(name = "last_event_at")
    private Instant lastEventAt;

    @Column(name = "last_rebuild_at")
    private Instant lastRebuildAt;

    @Column(name = "last_rebuild_events", nullable = false)
    private long lastRebuildEvents;

    protected ProjectionStatus() {
    }

    void applied(Instant at) {
        eventsApplied++;
        if (at != null && (lastEventAt == null || at.isAfter(lastEventAt))) {
            lastEventAt = at;
        }
    }

    void reset() {
        eventsApplied = 0;
        lastEventAt = null;
    }

    void rebuilt(Instant at, long events) {
        lastRebuildAt = at;
        lastRebuildEvents = events;
    }

    public long getEventsApplied() { return eventsApplied; }
    public Instant getLastEventAt() { return lastEventAt; }
    public Instant getLastRebuildAt() { return lastRebuildAt; }
    public long getLastRebuildEvents() { return lastRebuildEvents; }
}
