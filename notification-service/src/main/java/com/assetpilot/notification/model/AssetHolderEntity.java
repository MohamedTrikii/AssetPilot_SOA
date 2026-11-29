package com.assetpilot.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Employé qui détient un équipement, tenu à jour à partir des événements d'affectation.
 * Permet de prévenir l'employé des interventions sur son équipement sans appeler l'Asset Service.
 */
@Entity
@Table(name = "asset_holders")
public class AssetHolderEntity {

    @Id
    @Column(length = 64)
    private String assetId;

    @Column(nullable = false)
    private Long employeeId;

    @Column(length = 120)
    private String employeeName;

    @Column(nullable = false)
    private Instant updatedAt;

    protected AssetHolderEntity() {
    }

    public AssetHolderEntity(String assetId, Long employeeId, String employeeName, Instant updatedAt) {
        this.assetId = assetId;
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.updatedAt = updatedAt;
    }

    public String getAssetId() {
        return assetId;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void update(Long employeeId, String employeeName, Instant at) {
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.updatedAt = at;
    }
}
