package com.revature.lms.notification;

import com.revature.lms.notification.Notification.Priority;
import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import com.revature.lms.notification.NotificationDtos.UnreadCountResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class NotificationService {
    static final int MAX_PAGE_SIZE = 50;

    /** Other modules publish this event */
    public record NotificationEvent(Long recipientId, NotificationType type, String title, String message, Priority priority) {
        public NotificationEvent {
            // Falls back to type default
            if (priority == null) {
                priority = type.defaultPriority();
            }
        }
        public NotificationEvent(Long recipientId, NotificationType type, String title, String message) {
            this(recipientId, type, title, message, null);
        }
        /** Last try failure is HIGH */
        public static NotificationEvent attemptGraded(Long recipientId, String course, int score, boolean passed, Integer attemptsLeft) {
            if (passed) {
                return new NotificationEvent(recipientId, NotificationType.ATTEMPT_GRADED, "Quiz passed",
                        "You passed " + course + " with " + score + "%.", Priority.MEDIUM);
            }
            if (attemptsLeft == null || attemptsLeft < 0) {
                return new NotificationEvent(recipientId, NotificationType.ATTEMPT_GRADED, "Quiz not passed",
                        "You scored " + score + "% on " + course + ". You may try again.", Priority.MEDIUM);
            }
            return new NotificationEvent(recipientId, NotificationType.ATTEMPT_GRADED, "Quiz not passed",
                    "You scored " + score + "% on " + course + ". " + attemptsText(attemptsLeft),
                    attemptsLeft <= 1 ? Priority.HIGH : Priority.MEDIUM);
        }
        /** One line for M4 enrolment */
        public static NotificationEvent enrolled(Long learnerId, String course) {
            return new NotificationEvent(learnerId, NotificationType.ENROLMENT_CREATED, "Enrolment confirmed",
                    "You are now enrolled in " + course + ".");
        }
        /** One line for M4 completion */
        public static NotificationEvent courseCompleted(Long learnerId, String course) {
            return new NotificationEvent(learnerId, NotificationType.COURSE_COMPLETED, "Course completed",
                    "Congratulations! You completed " + course + ".");
        }
        /** One line for M2 publishing */
        public static NotificationEvent coursePublished(Long recipientId, String course) {
            return new NotificationEvent(recipientId, NotificationType.COURSE_PUBLISHED, "New course available",
                    course + " has just been published.");
        }
        /** Plural aware attempts text */
        static String attemptsText(int left) {
            if (left <= 0) {
                return "No attempts left. Please contact your trainer.";
            }
            return left + (left == 1 ? " attempt left." : " attempts left.");
        }
    }

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public PageResponse<NotificationResponse> getNotifications(Long userId, int page, int size, boolean unreadOnly, Priority priority) {
        // Keep paging in range
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE));
        Page<Notification> result;
        if (priority == null) {
            result = unreadOnly
                    ? notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(userId, pageable)
                    : notificationRepository.findByRecipientIdOrderByCreatedAtDescNotificationIdDesc(userId, pageable);
        } else {
            result = unreadOnly
                    ? notificationRepository.findByRecipientIdAndReadFalseAndPriorityOrderByCreatedAtDescNotificationIdDesc(userId, priority, pageable)
                    : notificationRepository.findByRecipientIdAndPriorityOrderByCreatedAtDescNotificationIdDesc(userId, priority, pageable);
        }
        return PageResponse.from(result, NotificationResponse::from);
    }
    // Unread by urgency first
    public List<NotificationResponse> getTop(Long userId, int limit) {
        int size = Math.clamp(limit, 1, MAX_PAGE_SIZE);
        List<Notification> top = new ArrayList<>(
                notificationRepository.findTop50ByRecipientIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(userId));
        top.sort(Comparator.comparing(Notification::getPriority));
        if (top.size() < size) {
            top.addAll(notificationRepository.findByRecipientIdAndReadTrueOrderByCreatedAtDescNotificationIdDesc(
                    userId, PageRequest.of(0, size - top.size())));
        }
        return top.stream().limit(size).map(NotificationResponse::from).toList();
    }
    public UnreadCountResponse getUnreadCount(Long userId) {
        return new UnreadCountResponse(notificationRepository.countByRecipientIdAndReadFalse(userId),
                notificationRepository.countByRecipientIdAndReadFalseAndPriority(userId, Priority.HIGH));
    }
    @Transactional
    public NotificationResponse markAsRead(Long userId, Long notificationId) {
        // Hides other users' notifications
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
                new Notification(event.recipientId(), event.type(), event.priority(), event.title(), event.message()));
        return NotificationResponse.from(saved);
    }
    // Admin announcement to many users
    @Transactional
    public int broadcast(List<Long> recipientIds, Priority priority, String title, String message) {
        notificationRepository.saveAll(recipientIds.stream()
                .map(id -> new Notification(id, NotificationType.SYSTEM, priority, title, message))
                .toList());
        return recipientIds.size();
    }
    // Saves only after publisher commits
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onNotificationEvent(NotificationEvent event) {
        send(event);
    }
}
