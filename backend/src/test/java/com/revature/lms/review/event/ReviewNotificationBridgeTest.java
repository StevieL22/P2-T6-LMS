package com.revature.lms.review.event;

import com.revature.lms.notification.Notification.Priority;
import com.revature.lms.notification.NotificationService.NotificationEvent;
import com.revature.lms.notification.NotificationType;
import com.revature.lms.review.domain.enums.ReviewStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import static com.revature.lms.review.ReviewFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Turns my ReviewModeratedEvent into M6's NotificationEvent (M6 saves it after my transaction commits). */
class ReviewNotificationBridgeTest {

    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final ReviewNotificationBridge bridge = new ReviewNotificationBridge(publisher);

    private NotificationEvent sent() {
        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(publisher).publishEvent(captor.capture());
        return captor.getValue();
    }

    @Test
    void approvedReviewNotifiesTheLearner() {
        bridge.onReviewModerated(new ReviewModeratedEvent(REVIEW_ID, ENROLLMENT_ID, COURSE_ID, "Java Fundamentals",
                LEARNER_ID, ReviewStatus.APPROVED, null, ADMIN_ID, NOW));

        NotificationEvent event = sent();
        assertThat(event.recipientId()).isEqualTo(LEARNER_ID);
        assertThat(event.type()).isEqualTo(NotificationType.REVIEW_MODERATED);
        assertThat(event.priority()).isEqualTo(Priority.LOW);
        assertThat(event.title()).isEqualTo("Your review was approved");
        assertThat(event.message()).contains("Java Fundamentals").contains("now visible");
    }

    @Test
    void rejectedReviewTellsTheLearnerWhy() {
        bridge.onReviewModerated(new ReviewModeratedEvent(REVIEW_ID, ENROLLMENT_ID, COURSE_ID, "Java Fundamentals",
                LEARNER_ID, ReviewStatus.REJECTED, "Contains a phone number", ADMIN_ID, NOW));

        NotificationEvent event = sent();
        assertThat(event.title()).isEqualTo("Your review was not approved");
        assertThat(event.message()).contains("Java Fundamentals").contains("Contains a phone number");
    }

    @Test
    void missingCourseNameStillReadsWell() {
        bridge.onReviewModerated(new ReviewModeratedEvent(REVIEW_ID, ENROLLMENT_ID, COURSE_ID, null,
                LEARNER_ID, ReviewStatus.APPROVED, null, ADMIN_ID, NOW));

        assertThat(sent().message()).contains("your course");
    }
}
