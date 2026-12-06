package com.revature.lms.review.trainerfeedback.event;

import com.revature.lms.notification.NotificationService.NotificationEvent;
import com.revature.lms.notification.NotificationType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** FeedbackRequestedEvent -> one M6 notification per enrolled learner (M6 saves them after my commit). */
class TrainerFeedbackNotificationBridgeTest {

    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final TrainerFeedbackNotificationBridge bridge = new TrainerFeedbackNotificationBridge(publisher);

    @Test
    void everyEnrolledLearnerIsAskedAndToldItIsAnonymous() {
        bridge.onFeedbackRequested(new FeedbackRequestedEvent(300L, 1L, "Java Fundamentals", 5L, "Week 1 please",
                Instant.parse("2026-12-11T12:00:00Z"), List.of(7L, 8L), Instant.parse("2026-12-04T12:00:00Z")));

        ArgumentCaptor<NotificationEvent> sent = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(publisher, times(2)).publishEvent(sent.capture());
        assertThat(sent.getAllValues()).extracting(NotificationEvent::recipientId).containsExactly(7L, 8L);
        NotificationEvent first = sent.getAllValues().get(0);
        assertThat(first.type()).isEqualTo(NotificationType.SYSTEM);
        assertThat(first.title()).isEqualTo("Your trainer asked for feedback");
        assertThat(first.message()).contains("Java Fundamentals").contains("anonymous");
    }

    @Test
    void noLearnersNoNotificationsAndAMissingCourseNameStillReads() {
        bridge.onFeedbackRequested(new FeedbackRequestedEvent(300L, 1L, null, 5L, null, null, List.of(), Instant.now()));
        verifyNoInteractions(publisher);

        bridge.onFeedbackRequested(new FeedbackRequestedEvent(300L, 1L, " ", 5L, null, null, List.of(7L), Instant.now()));
        ArgumentCaptor<NotificationEvent> sent = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(publisher).publishEvent(sent.capture());
        assertThat(sent.getValue().message()).contains("your course");
    }
}
