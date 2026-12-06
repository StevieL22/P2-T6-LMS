package com.revature.lms.review.event;

import com.revature.lms.notification.NotificationService.NotificationEvent;
import com.revature.lms.notification.NotificationType;
import com.revature.lms.review.domain.enums.ReviewStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Connects M5 to M6 (already on develop) without editing M6: turns my ReviewModeratedEvent into M6's
 * NotificationEvent. This is a plain @EventListener, so it runs inside my transaction; M6's
 * @TransactionalEventListener then saves the notification only after my transaction commits
 * (if moderation fails and rolls back, no notification is sent).
 */
@Component
public class ReviewNotificationBridge {

    private final ApplicationEventPublisher publisher;

    public ReviewNotificationBridge(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @EventListener
    public void onReviewModerated(ReviewModeratedEvent event) {
        String course = event.courseName() == null || event.courseName().isBlank() ? "your course" : event.courseName();
        String title;
        String message;
        if (event.status() == ReviewStatus.APPROVED) {
            title = "Your review was approved";
            message = "Your review of " + course + " is now visible to other learners.";
        } else {
            title = "Your review was not approved";
            message = "Your review of " + course + " was not approved. Reason: " + event.reason()
                    + " You can edit it and submit it again.";
        }
        publisher.publishEvent(new NotificationEvent(event.learnerId(), NotificationType.REVIEW_MODERATED, title, message));
    }
}
