package com.assetpilot.notification.repository;

import com.assetpilot.notification.model.NotificationEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<NotificationEntity, String> {

    List<NotificationEntity> findByRecipientOrderByCreatedAtDescIdDesc(String recipient, Pageable pageable);

    List<NotificationEntity> findByRecipientAndReadAtIsNullOrderByCreatedAtDescIdDesc(String recipient,
                                                                                        Pageable pageable);

    long countByRecipientAndReadAtIsNull(String recipient);

    List<NotificationEntity> findByEventId(String eventId);

    @Modifying
    @Query("update NotificationEntity n set n.readAt = :at where n.recipient = :recipient and n.readAt is null")
    int markAllRead(@Param("recipient") String recipient, @Param("at") Instant at);
}
