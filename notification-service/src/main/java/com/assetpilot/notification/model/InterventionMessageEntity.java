package com.assetpilot.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Message du fil d'une intervention, entre l'employé demandeur et le service IT (US-069). */
@Entity
@Table(name = "intervention_messages")
public class InterventionMessageEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "intervention_id", nullable = false, length = 64)
    private String interventionId;

    @Column(name = "asset_id", length = 64)
    private String assetId;

    @Column(nullable = false, length = 64)
    private String author;

    @Column(name = "author_name", length = 120)
    private String authorName;

    @Column(nullable = false, length = 2000)
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InterventionMessageEntity() {
    }

    public InterventionMessageEntity(String id, String interventionId, String assetId, String author,
                                     String authorName, String body, Instant createdAt) {
        this.id = id;
        this.interventionId = interventionId;
        this.assetId = assetId;
        this.author = author;
        this.authorName = authorName;
        this.body = body;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getInterventionId() { return interventionId; }
    public String getAssetId() { return assetId; }
    public String getAuthor() { return author; }
    public String getAuthorName() { return authorName; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
}
