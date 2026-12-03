package com.assetpilot.reporting.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Projection : occupation d'une licence. Les événements license.* portent l'état après l'opération
 * (seatsTotal, seatsUsed) : la projection garde le plus récent, quel que soit l'ordre d'arrivée.
 */
@Entity
@Table(name = "license_usage")
public class LicenseUsage {

    @Id
    @Column(name = "license_id", length = 64)
    private String licenseId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "seats_total", nullable = false)
    private int seatsTotal;

    @Column(name = "seats_used", nullable = false)
    private int seatsUsed;

    @Column(name = "expires_on")
    private LocalDate expiresOn;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected LicenseUsage() {
    }

    public LicenseUsage(String licenseId, String productName) {
        this.licenseId = licenseId;
        this.productName = productName;
    }

    void update(String product, Long total, Long used, LocalDate expires, Instant at) {
        if (updatedAt != null && at != null && at.isBefore(updatedAt)) {
            return; // état plus ancien que celui déjà projeté
        }
        if (product != null) productName = product;
        if (total != null) seatsTotal = total.intValue();
        if (used != null) seatsUsed = used.intValue();
        if (expires != null) expiresOn = expires;
        updatedAt = at;
    }

    public String getLicenseId() { return licenseId; }
    public String getProductName() { return productName; }
    public int getSeatsTotal() { return seatsTotal; }
    public int getSeatsUsed() { return seatsUsed; }
    public LocalDate getExpiresOn() { return expiresOn; }
    public Instant getUpdatedAt() { return updatedAt; }
}
