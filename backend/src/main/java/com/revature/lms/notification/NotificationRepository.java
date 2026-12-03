package com.revature.lms.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // Newest first; id breaks ties when created_at matches
    Page<Notification> findByRecipientIdOrderByCreatedAtDescNotificationIdDesc(Long recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(Long recipientId, Pageable pageable);

    long countByRecipientIdAndReadFalse(Long recipientId);

    // Only finds it if it belongs to this user
    Optional<Notification> findByNotificationIdAndRecipientId(Long notificationId, Long recipientId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Notification n
            set n.read = true, n.readAt = :now
            where n.recipientId = :recipientId and n.read = false
            """)
    int markAllRead(@Param("recipientId") Long recipientId, @Param("now") Instant now);
}
