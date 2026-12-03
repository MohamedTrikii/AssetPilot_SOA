package com.assetpilot.reporting.projection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequestView, String> {

    /** Demandes encore ouvertes, regroupées par équipement (une seule requête pour toute une liste). */
    @Query("select r.assetId, count(r) from MaintenanceRequestView r "
            + "where r.assetId in :assetIds and r.status not in :closed group by r.assetId")
    List<Object[]> countByAssetExcludingStatus(Collection<String> assetIds, Collection<MaintenanceRequestView.Status> closed);

    default List<Object[]> countOpenByAsset(Collection<String> assetIds) {
        return countByAssetExcludingStatus(assetIds,
                List.of(MaintenanceRequestView.Status.COMPLETED, MaintenanceRequestView.Status.CANCELLED));
    }
}
