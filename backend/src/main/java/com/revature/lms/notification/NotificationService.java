package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    static final int MAX_PAGE_SIZE = 50;

    /** Other modules publish this to notify a user, e.g. M4 after an enrolment or a graded attempt. */
    public record NotificationEvent(Long recipientId, NotificationType type, String title, String message) {
    }

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public PageResponse<NotificationResponse> getNotifications(Long userId, int page, int size, boolean unreadOnly) {
        // Keep paging in a sane range
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE));
        Page<Notification> result = unreadOnly
                ? notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(userId, pageable)
                : notificationRepository.findByRecipientIdOrderByCreatedAtDescNotificationIdDesc(userId, pageable);
        return PageResponse.from(result, NotificationResponse::from);
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByRecipientIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markAsRead(Long userId, Long notificationId) {
        // 404 for someone else's notification too, so ids can't be probed
        Notification notification = notificationRepository
                .findByNotificationIdAndRecipientId(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Notification " + notificationId + " not found"));
        notification.markRead(Instant.now());
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return notificationRepository.markAllRead(userId, Instant.now());
    }

    @Transactional
    public NotificationResponse send(NotificationEvent event) {
        Notification saved = notificationRepository.save(
                new Notification(event.recipientId(), event.type(), event.title(), event.message()));
        return NotificationResponse.from(saved);
    }

    // Saves only after the publisher's transaction commits, so a failed enrolment sends nothing
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onNotificationEvent(NotificationEvent event) {
        send(event);
    }
}
