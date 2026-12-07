package com.revature.lms.notification;

import com.revature.lms.notification.Notification.Priority;
import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import com.revature.lms.notification.NotificationService.NotificationEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Real repository on H2 database
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:lms-notification-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.default_schema=monolith",
        "spring.flyway.enabled=false",
        "spring.sql.init.mode=never"
})
@Import(NotificationService.class)
class NotificationServiceTest {
    private static final Long LEARNER = 1L;
    private static final Long OTHER_USER = 2L;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private ApplicationEventPublisher eventPublisher;
    @Autowired
    private PlatformTransactionManager transactionManager;
    private NotificationResponse send(Long recipientId, String title) {
        return notificationService.send(new NotificationEvent(recipientId, NotificationType.SYSTEM, title, "Message"));
    }

    @Test
    void listsOwnNotificationsNewestFirstWithPaging() {
        for (int i = 1; i <= 12; i++) {
            send(LEARNER, "Notice " + i);
        }
        send(OTHER_USER, "Not mine");

        PageResponse<NotificationResponse> first = notificationService.getNotifications(LEARNER, 0, 10, false, null);
        PageResponse<NotificationResponse> second = notificationService.getNotifications(LEARNER, 1, 10, false, null);

        assertEquals(10, first.content().size());
        assertEquals(2, second.content().size());
        assertEquals(12, first.totalElements());
        assertEquals(2, first.totalPages());
        assertEquals("Notice 12", first.content().getFirst().title());
    }

    @Test
    void typeSetsDefaultPriority() {
        NotificationResponse published = notificationService.send(
                new NotificationEvent(LEARNER, NotificationType.COURSE_PUBLISHED, "New course", "Docker"));
        NotificationResponse enrolled = notificationService.send(
                new NotificationEvent(LEARNER, NotificationType.ENROLMENT_CREATED, "Enrolled", "SQL Basics"));

        assertEquals(Priority.LOW, published.priority());
        assertEquals(Priority.MEDIUM, enrolled.priority());
    }

    @Test
    void readyMadeEventsForOtherModules() {
        NotificationEvent enrolled = NotificationEvent.enrolled(LEARNER, "Java Fundamentals");
        NotificationEvent completed = NotificationEvent.courseCompleted(LEARNER, "Java Fundamentals");
        NotificationEvent published = NotificationEvent.coursePublished(LEARNER, "React Basics");

        assertEquals(NotificationType.ENROLMENT_CREATED, enrolled.type());
        assertEquals("You are now enrolled in Java Fundamentals.", enrolled.message());
        assertEquals(Priority.MEDIUM, completed.priority());
        assertEquals("Congratulations! You completed Java Fundamentals.", completed.message());
        assertEquals(Priority.LOW, published.priority());
        assertEquals("React Basics has just been published.", published.message());
        assertEquals("2 attempts left.", NotificationEvent.attemptsText(2));
        assertEquals("No attempts left. Please contact your trainer.", NotificationEvent.attemptsText(0));
    }

    @Test
    void attemptGradedPicksPriorityFromResult() {
        NotificationEvent passed = NotificationEvent.attemptGraded(LEARNER, "SQL Basics", 90, true, 2);
        NotificationEvent lastTry = NotificationEvent.attemptGraded(LEARNER, "SQL Basics", 40, false, 1);
        NotificationEvent moreTries = NotificationEvent.attemptGraded(LEARNER, "SQL Basics", 40, false, 2);

        assertEquals(Priority.MEDIUM, passed.priority());
        assertEquals("Quiz passed", passed.title());
        assertEquals(Priority.HIGH, lastTry.priority());
        assertEquals("You scored 40% on SQL Basics. 1 attempt left.", lastTry.message());
        assertEquals(Priority.MEDIUM, moreTries.priority());
    }

    @Test
    void filtersByPriorityAndCountsHigh() {
        notificationService.send(new NotificationEvent(LEARNER, NotificationType.SYSTEM, "Urgent", "Now", Priority.HIGH));
        notificationService.send(new NotificationEvent(LEARNER, NotificationType.SYSTEM, "Later", "Soon", Priority.LOW));

        PageResponse<NotificationResponse> high = notificationService.getNotifications(LEARNER, 0, 10, false, Priority.HIGH);

        assertEquals(1, high.totalElements());
        assertEquals("Urgent", high.content().getFirst().title());
        assertEquals(2, notificationService.getUnreadCount(LEARNER).count());
        assertEquals(1, notificationService.getUnreadCount(LEARNER).highCount());
    }

    @Test
    void topPutsUrgentUnreadFirstThenRecentRead() {
        notificationService.send(new NotificationEvent(LEARNER, NotificationType.SYSTEM, "Old urgent", "A", Priority.HIGH));
        notificationService.send(new NotificationEvent(LEARNER, NotificationType.SYSTEM, "New low", "B", Priority.LOW));
        NotificationResponse read = notificationService.send(new NotificationEvent(LEARNER, NotificationType.SYSTEM, "Seen", "C"));
        notificationService.markAsRead(LEARNER, read.notificationId());

        List<NotificationResponse> top = notificationService.getTop(LEARNER, 5);

        assertEquals(List.of("Old urgent", "New low", "Seen"), top.stream().map(NotificationResponse::title).toList());
        assertEquals(2, notificationService.getTop(LEARNER, 2).size());
    }

    @Test
    void broadcastSendsOnePerRecipient() {
        int sent = notificationService.broadcast(List.of(LEARNER, OTHER_USER), Priority.HIGH, "Maintenance", "Tonight");

        assertEquals(2, sent);
        NotificationResponse mine = notificationService.getNotifications(LEARNER, 0, 10, false, null).content().getFirst();
        assertEquals(NotificationType.SYSTEM, mine.notificationType());
        assertEquals(Priority.HIGH, mine.priority());
        assertEquals(1, notificationService.getUnreadCount(OTHER_USER).highCount());
    }

    @Test
    void clampsPageSizeAndNegativePage() {
        send(LEARNER, "Only one");

        PageResponse<NotificationResponse> result = notificationService.getNotifications(LEARNER, -3, 500, false, null);

        assertEquals(0, result.page());
        assertEquals(NotificationService.MAX_PAGE_SIZE, result.size());
    }

    @Test
    void emptyListStillReportsOnePage() {
        PageResponse<NotificationResponse> result = notificationService.getNotifications(LEARNER, 0, 10, false, null);

        assertTrue(result.content().isEmpty());
        assertEquals(1, result.totalPages());
    }

    @Test
    void filtersAndCountsUnread() {
        NotificationResponse read = send(LEARNER, "Read");
        send(LEARNER, "Unread");
        notificationService.markAsRead(LEARNER, read.notificationId());

        PageResponse<NotificationResponse> unread = notificationService.getNotifications(LEARNER, 0, 10, true, null);

        assertEquals(1, unread.totalElements());
        assertEquals("Unread", unread.content().getFirst().title());
        assertEquals(1, notificationService.getUnreadCount(LEARNER).count());
    }

    @Test
    void markAsReadKeepsTheFirstReadTime() {
        NotificationResponse created = send(LEARNER, "Hello");

        NotificationResponse first = notificationService.markAsRead(LEARNER, created.notificationId());
        NotificationResponse again = notificationService.markAsRead(LEARNER, created.notificationId());

        assertTrue(first.isRead());
        assertNotNull(first.readAt());
        assertEquals(first.readAt(), again.readAt());
    }

    @Test
    void cannotMarkSomeoneElsesNotification() {
        NotificationResponse theirs = send(OTHER_USER, "Theirs");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> notificationService.markAsRead(LEARNER, theirs.notificationId()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }
    @Test
    void markAllAsReadOnlyTouchesOwnUnread() {
        send(LEARNER, "A");
        send(LEARNER, "B");
        send(OTHER_USER, "C");

        assertEquals(2, notificationService.markAllAsRead(LEARNER));
        assertEquals(0, notificationService.getUnreadCount(LEARNER).count());
        assertEquals(1, notificationService.getUnreadCount(OTHER_USER).count());
    }

    // Event tests use unique recipients

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void eventIsSavedAfterThePublisherCommits() {
        Long recipient = 901L;
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                eventPublisher.publishEvent(new NotificationEvent(recipient, NotificationType.ENROLMENT_CREATED, "Enrolment confirmed", "Java Fundamentals")));

        assertEquals(1, notificationRepository.countByRecipientIdAndReadFalse(recipient));
    }
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void eventIsDroppedWhenThePublisherRollsBack() {
        Long recipient = 902L;
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            eventPublisher.publishEvent(new NotificationEvent(recipient, NotificationType.ENROLMENT_CREATED, "Enrolment confirmed", "Java Fundamentals"));
            status.setRollbackOnly();
        });

        assertEquals(0, notificationRepository.countByRecipientIdAndReadFalse(recipient));
    }
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void eventWithoutATransactionIsSavedStraightAway() {
        Long recipient = 903L;
        eventPublisher.publishEvent(new NotificationEvent(recipient, NotificationType.SYSTEM, "Maintenance", "Saturday 10 PM"));

        assertEquals(1, notificationRepository.countByRecipientIdAndReadFalse(recipient));
    }
}
