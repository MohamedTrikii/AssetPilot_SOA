package com.assetpilot.maintenance.repository;

import com.assetpilot.maintenance.model.InterventionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface InterventionRepository extends JpaRepository<InterventionEntity, String> {

    /** Une intervention a-t-elle déjà été planifiée pour cette demande ? (escalade, US-071) */
    boolean existsByMaintenanceRequestId(String maintenanceRequestId);

    List<InterventionEntity> findByMaintenanceRequestIdIn(Collection<String> maintenanceRequestIds);
}
