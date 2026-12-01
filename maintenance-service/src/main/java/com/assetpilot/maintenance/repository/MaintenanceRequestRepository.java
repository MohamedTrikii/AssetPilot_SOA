package com.assetpilot.maintenance.repository;

import com.assetpilot.maintenance.model.MaintenanceRequestEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequestEntity, String> {

    /** Demandes déclarées par {@code requestedBy} ou portant sur l'un des équipements (portail employé, US-070) */
    @Query("select r from MaintenanceRequestEntity r where r.requestedBy = :requestedBy or r.assetId in :assetIds"
            + " order by r.createdAt desc, r.id desc")
    List<MaintenanceRequestEntity> findForEmployee(@Param("requestedBy") String requestedBy,
                                                   @Param("assetIds") Collection<String> assetIds, Pageable page);
}
