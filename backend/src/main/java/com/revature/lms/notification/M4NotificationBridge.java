package com.revature.lms.notification;

import com.revature.lms.assessment.event.AttemptGradedEvent;
import com.revature.lms.enrolment.event.CourseCompletedEvent;
import com.revature.lms.enrolment.event.EnrolmentCreatedEvent;
import com.revature.lms.notification.Notification.Priority;
import com.revature.lms.notification.NotificationService.NotificationEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class M4NotificationBridge {

    private final ApplicationEventPublisher events;

    public M4NotificationBridge(ApplicationEventPublisher events) {
        this.events = events;
    }

    @EventListener
    public void onEnrolmentCreated(EnrolmentCreatedEvent event) {
        events.publishEvent(new NotificationEvent(event.trainerId(), NotificationType.ENROLMENT_CREATED,
                "New learner enrolled", "A learner enrolled in " + event.courseTitle() + "."));
    }

    @EventListener
    public void onCourseCompleted(CourseCompletedEvent event) {
        events.publishEvent(new NotificationEvent(event.learnerId(), NotificationType.COURSE_COMPLETED,
                "Course completed", "You completed " + event.courseTitle() + "."));
    }

    @EventListener
    public void onAttemptGraded(AttemptGradedEvent event) {
        int roundedScore = (int) Math.round(event.scorePercent());
        NotificationEvent notification;
        if (event.attemptsLeft() < 0 && !event.passed()) {
            notification = new NotificationEvent(event.learnerId(), NotificationType.ATTEMPT_GRADED,
                    "Quiz not passed", "You scored " + roundedScore + "% on " + event.courseTitle()
                    + ". You may try again.", Priority.MEDIUM);
        } else {
            notification = NotificationEvent.attemptGraded(event.learnerId(), event.courseTitle(), roundedScore,
                    event.passed(), event.attemptsLeft());
        }
        events.publishEvent(notification);
    }
}
