package com.assetpilot.asset_service.repository;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.domain.EquipmentStatus;
import com.assetpilot.asset_service.domain.EquipmentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    Optional<Equipment> findByAssetTag(String assetTag);

    /** Lookup batch utilisé pour enrichir les résultats ListExpiringWarranties (US-121). */
    List<Equipment> findAllByAssetTagIn(List<String> assetTags);

    boolean existsByAssetTag(String assetTag);

    boolean existsBySerialNumber(String serialNumber);

    /**
     * Liste filtrée, triée et paginée (US-012). {@code pattern} est un motif LIKE déjà en minuscules
     * et échappé (voir EquipmentService), ou null pour ne pas filtrer sur le texte.
     */
    @Query("""
            select e from Equipment e
            where (:status is null or e.status = :status)
              and (:type is null or e.type = :type)
              and (:pattern is null
                   or lower(e.assetTag) like :pattern escape '\\'
                   or lower(e.name) like :pattern escape '\\'
                   or lower(e.serialNumber) like :pattern escape '\\'
                   or lower(coalesce(e.brand, '')) like :pattern escape '\\'
                   or lower(coalesce(e.model, '')) like :pattern escape '\\')
            """)
    Page<Equipment> search(@Param("status") EquipmentStatus status,
                           @Param("type") EquipmentType type,
                           @Param("pattern") String pattern,
                           Pageable pageable);

    @Query("""
            select e from Equipment e
            where e.type = :type
              and e.status = :status
            order by case when e.purchaseDate is null then 1 else 0 end,
                     e.purchaseDate asc,
                     e.id asc
            """)
    List<Equipment> findRecommendations(@Param("type") EquipmentType type,
                                        @Param("status") EquipmentStatus status,
                                        Pageable pageable);
}
