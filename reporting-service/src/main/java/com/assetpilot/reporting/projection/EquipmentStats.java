package com.assetpilot.reporting.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Projection : statistiques d'un équipement (clé : assetId, l'étiquette d'inventaire). */
@Entity
@Table(name = "equipment_stats")
public class EquipmentStats {

    @Id
    @Column(name = "asset_id", length = 120)
    private String assetId;

    @Column(length = 200)
    private String name;

    @Column(name = "holder_employee_id")
    private Long holderEmployeeId;

    @Column(name = "holder_name", length = 200)
    private String holderName;

    @Column(name = "assignment_count", nullable = false)
    private int assignmentCount;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "completed_interventions", nullable = false)
    private int completedInterventions;

    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    protected EquipmentStats() {
    }

    public EquipmentStats(String assetId) {
        this.assetId = assetId;
    }

    void touch(Instant at) {
        if (at != null && (lastActivityAt == null || at.isAfter(lastActivityAt))) {
            lastActivityAt = at;
        }
    }

    void rename(String newName) {
        if (newName != null) {
            name = newName;
        }
    }

    void assignTo(Long employeeId, String employeeName) {
        holderEmployeeId = employeeId;
        holderName = employeeName;
        assignmentCount++;
    }

    void returnedBy(Long employeeId) {
        if (holderEmployeeId == null || holderEmployeeId.equals(employeeId)) {
            holderEmployeeId = null;
            holderName = null;
        }
    }

    void failureDeclared() {
        failureCount++;
    }

    void interventionCompleted() {
        completedInterventions++;
    }

    public String getAssetId() { return assetId; }
    public String getName() { return name; }
    public Long getHolderEmployeeId() { return holderEmployeeId; }
    public String getHolderName() { return holderName; }
    public int getAssignmentCount() { return assignmentCount; }
    public int getFailureCount() { return failureCount; }
    public int getCompletedInterventions() { return completedInterventions; }
    public Instant getLastActivityAt() { return lastActivityAt; }
}
