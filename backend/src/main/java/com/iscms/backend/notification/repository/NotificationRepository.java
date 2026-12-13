package com.iscms.backend.notification.repository;

import com.iscms.backend.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientUserIdAndHiddenFalseOrderByCreatedAtDesc(Long recipientUserId, Pageable pageable);

    Page<Notification> findByRecipientUserIdAndHiddenFalseAndReadFalseOrderByCreatedAtDesc(Long recipientUserId, Pageable pageable);

    long countByRecipientUserIdAndHiddenFalseAndReadFalse(Long recipientUserId);

    Optional<Notification> findByIdAndRecipientUserIdAndHiddenFalse(Long id, Long recipientUserId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true, n.readAt = :now WHERE n.recipientUserId = :userId AND n.read = false AND n.hidden = false")
    int markAllRead(@Param("userId") Long userId, @Param("now") Instant now);
}
