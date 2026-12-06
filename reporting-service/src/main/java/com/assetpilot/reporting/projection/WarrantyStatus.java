package com.assetpilot.reporting.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** Projection : dernière garantie connue d'un équipement. */
@Entity
@Table(name = "warranty_status")
public class WarrantyStatus {

    @Id
    @Column(name = "asset_id", length = 120)
    private String assetId;

    @Column(name = "equipment_name", length = 200)
    private String equipmentName;

    @Column(name = "contract_number", length = 120)
    private String contractNumber;

    @Column(length = 200)
    private String provider;

    @Column(name = "coverage_type", length = 40)
    private String coverageType;

    @Column(name = "end_date")
    private LocalDate endDate;

    protected WarrantyStatus() {
    }

    public WarrantyStatus(String assetId) {
        this.assetId = assetId;
    }

    void update(String name, String contract, String provider, String coverage, LocalDate end) {
        if (name != null) equipmentName = name;
        if (contract != null) contractNumber = contract;
        if (provider != null) this.provider = provider;
        if (coverage != null) coverageType = coverage;
        if (end != null) endDate = end;
    }

    public String getAssetId() { return assetId; }
    public String getEquipmentName() { return equipmentName; }
    public String getContractNumber() { return contractNumber; }
    public String getProvider() { return provider; }
    public String getCoverageType() { return coverageType; }
    public LocalDate getEndDate() { return endDate; }
}
