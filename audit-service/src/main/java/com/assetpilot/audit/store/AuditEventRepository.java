package com.assetpilot.audit.store;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface AuditEventRepository extends JpaRepository<AuditEventEntity, Long>,
        JpaSpecificationExecutor<AuditEventEntity> {

    boolean existsByEventId(String eventId);

    Optional<AuditEventEntity> findTopByOrderBySequenceDesc();

    /** Lot suivant de la chaîne, dans l'ordre (parcours par curseur pour la vérification et le replay). */
    List<AuditEventEntity> findBySequenceGreaterThanOrderBySequenceAsc(long after, Pageable limit);
}
