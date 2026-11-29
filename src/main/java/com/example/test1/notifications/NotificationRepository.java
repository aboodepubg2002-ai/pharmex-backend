package com.example.test1.notifications;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<AppNotification, UUID> {
    Page<AppNotification> findByRecipient_Id(UUID recipientId, Pageable page);
    Page<AppNotification> findByRecipient_IdAndReadAtIsNull(UUID recipientId, Pageable page);
    long countByRecipient_IdAndReadAtIsNull(UUID recipientId);
    Optional<AppNotification> findByIdAndRecipient_Id(UUID id, UUID recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE AppNotification n SET n.readAt = :at WHERE n.recipient.id = :recipientId AND n.readAt IS NULL")
    int markAllRead(@Param("recipientId") UUID recipientId, @Param("at") Instant at);
}
