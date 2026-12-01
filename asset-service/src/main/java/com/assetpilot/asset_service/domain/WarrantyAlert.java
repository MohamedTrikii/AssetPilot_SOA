package com.assetpilot.asset_service.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;

/** Alerte d'expiration déjà envoyée pour une garantie et une date de fin (US-072). */
@Entity
@Table(name = "warranty_alert")
public class WarrantyAlert {

    @Embeddable
    public record Key(@Column(name = "warranty_ref", length = 64) String warrantyRef,
                      @Column(name = "end_date") LocalDate endDate) implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "asset_tag", nullable = false, length = 64)
    private String assetTag;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    protected WarrantyAlert() {
    }

    public WarrantyAlert(Key id, String assetTag, Instant sentAt) {
        this.id = id;
        this.assetTag = assetTag;
        this.sentAt = sentAt;
    }

    public Key getId() {
        return id;
    }

    public String getAssetTag() {
        return assetTag;
    }
}
