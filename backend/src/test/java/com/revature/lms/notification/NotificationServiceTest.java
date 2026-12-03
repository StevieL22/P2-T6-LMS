package com.revature.lms.notification;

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

import static org.junit.jupiter.api.Assertions.*;

// Real repository on H2, same setup as M1's tests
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

        PageResponse<NotificationResponse> first = notificationService.getNotifications(LEARNER, 0, 10, false);
        PageResponse<NotificationResponse> second = notificationService.getNotifications(LEARNER, 1, 10, false);

        assertEquals(10, first.content().size());
        assertEquals(2, second.content().size());
        assertEquals(12, first.totalElements());
        assertEquals(2, first.totalPages());
        assertEquals("Notice 12", first.content().getFirst().title());
    }

    @Test
    void clampsPageSizeAndNegativePage() {
        send(LEARNER, "Only one");

        PageResponse<NotificationResponse> result = notificationService.getNotifications(LEARNER, -3, 500, false);

        assertEquals(0, result.page());
        assertEquals(NotificationService.MAX_PAGE_SIZE, result.size());
    }

    @Test
    void emptyListStillReportsOnePage() {
        PageResponse<NotificationResponse> result = notificationService.getNotifications(LEARNER, 0, 10, false);

        assertTrue(result.content().isEmpty());
        assertEquals(1, result.totalPages());
    }

    @Test
    void filtersAndCountsUnread() {
        NotificationResponse read = send(LEARNER, "Read");
        send(LEARNER, "Unread");
        notificationService.markAsRead(LEARNER, read.notificationId());

        PageResponse<NotificationResponse> unread = notificationService.getNotifications(LEARNER, 0, 10, true);

        assertEquals(1, unread.totalElements());
        assertEquals("Unread", unread.content().getFirst().title());
        assertEquals(1, notificationService.getUnreadCount(LEARNER));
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
        assertEquals(0, notificationService.getUnreadCount(LEARNER));
        assertEquals(1, notificationService.getUnreadCount(OTHER_USER));
    }

    // Events below use their own recipients because they commit outside the test transaction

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
