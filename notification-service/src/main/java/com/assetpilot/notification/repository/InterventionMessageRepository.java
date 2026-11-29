package com.assetpilot.notification.repository;

import com.assetpilot.notification.model.InterventionMessageEntity;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterventionMessageRepository extends JpaRepository<InterventionMessageEntity, String> {

    List<InterventionMessageEntity> findByInterventionIdOrderByCreatedAtAscIdAsc(String interventionId, Pageable page);
}
