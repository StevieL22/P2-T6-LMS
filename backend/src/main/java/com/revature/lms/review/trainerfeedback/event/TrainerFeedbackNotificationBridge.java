package com.revature.lms.review.trainerfeedback.event;

import com.revature.lms.notification.NotificationService.NotificationEvent;
import com.revature.lms.notification.NotificationType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Connects trainer feedback to M6 (on develop) without editing M6: every learner of the course gets a SYSTEM
 * notification. Same pattern as ReviewNotificationBridge: a plain @EventListener inside my transaction; M6's
 * @TransactionalEventListener saves the notifications only after the request is committed.
 */
@Component
public class TrainerFeedbackNotificationBridge {

    static final String TITLE = "Your trainer asked for feedback";

    private final ApplicationEventPublisher publisher;

    public TrainerFeedbackNotificationBridge(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @EventListener
    public void onFeedbackRequested(FeedbackRequestedEvent event) {
        String course = event.courseName() == null || event.courseName().isBlank() ? "your course" : event.courseName();
        String message = "Please rate the teaching in " + course + " under Reviews > Feedback requests. "
                + "Your answers are anonymous to your trainer.";
        for (Long learnerId : event.learnerIds()) {
            publisher.publishEvent(new NotificationEvent(learnerId, NotificationType.SYSTEM, TITLE, message));
        }
    }
}
