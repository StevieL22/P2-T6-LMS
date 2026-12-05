package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.ModerationStatsResponse;
import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.RejectReviewRequest;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.event.ReviewModeratedEvent;
import com.revature.lms.review.exception.InvalidModerationException;
import com.revature.lms.review.exception.InvalidReviewRequestException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.exception.ReviewException;
import com.revature.lms.review.exception.ReviewNotFoundException;
import com.revature.lms.review.repository.ReviewRepository;
import com.revature.lms.review.repository.ReviewRepository.StatusCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.revature.lms.review.ReviewFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewModerationServiceTest {

    @Mock
    private ReviewRepository reviews;
    @Mock
    private CourseGateway courses;
    @Mock
    private ReviewerDirectory reviewers;
    @Mock
    private ApplicationEventPublisher events;

    private ReviewModerationService service;

    @BeforeEach
    void setUp() {
        service = new ReviewModerationService(reviews, courses, reviewers, events, CLOCK);
        lenient().when(courses.findNames(anyCollection())).thenReturn(Map.of(COURSE_ID, "Java Fundamentals"));
        lenient().when(reviewers.displayNames(anyCollection())).thenReturn(Map.of(LEARNER_ID, "Leo L."));
        lenient().when(reviews.saveAndFlush(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static void assertCode(Throwable thrown, HttpStatus status, String code) {
        assertThat(thrown).isInstanceOf(ReviewException.class);
        assertThat(((ReviewException) thrown).getStatus()).isEqualTo(status);
        assertThat(((ReviewException) thrown).getCode()).isEqualTo(code);
    }

    @Test
    void queueDefaultsToPendingOldestFirst() {
        when(reviews.findByStatusAndActiveTrue(any(ReviewStatus.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review(ReviewStatus.PENDING)), PageRequest.of(0, 20), 1));

        PageResponse<ReviewResponse> page = service.getQueue(ADMIN, null, 0, 20);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reviews).findByStatusAndActiveTrue(org.mockito.ArgumentMatchers.eq(ReviewStatus.PENDING), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(page.content().getFirst().reviewerName()).isEqualTo("Leo L.");
        assertThat(page.content().getFirst().courseName()).isEqualTo("Java Fundamentals");
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
    }

    @Test
    void queueCanFilterByAnyStatusOrShowAll() {
        when(reviews.findByStatusAndActiveTrue(any(ReviewStatus.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        when(reviews.findByActiveTrue(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.getQueue(ADMIN, "rejected", 0, 20);
        service.getQueue(ADMIN, "ALL", 0, 20);

        verify(reviews).findByStatusAndActiveTrue(org.mockito.ArgumentMatchers.eq(ReviewStatus.REJECTED), any(Pageable.class));
        verify(reviews).findByActiveTrue(any(Pageable.class));
    }

    @Test
    void unknownStatusFilterIs400() {
        assertCode(catchThrowable(() -> service.getQueue(ADMIN, "HIDDEN", 0, 20)), HttpStatus.BAD_REQUEST, "INVALID_STATUS");
        assertCode(catchThrowable(() -> service.getQueue(ADMIN, null, 0, 0)), HttpStatus.BAD_REQUEST, "INVALID_PAGE");
    }

    @Test
    void onlyAdminsModerate() {
        assertCode(catchThrowable(() -> service.getQueue(TRAINER, null, 0, 20)), HttpStatus.FORBIDDEN, "ROLE_NOT_ALLOWED");
        assertThatThrownBy(() -> service.getStats(LEARNER)).isInstanceOf(ReviewAccessDeniedException.class);
        assertThatThrownBy(() -> service.approve(LEARNER, REVIEW_ID)).isInstanceOf(ReviewAccessDeniedException.class);
        assertThatThrownBy(() -> service.reject(TRAINER, REVIEW_ID, new RejectReviewRequest("Not allowed here")))
                .isInstanceOf(ReviewAccessDeniedException.class);
        verifyNoInteractions(reviews);
    }

    @Test
    void statsCountEveryStatusIncludingZero() {
        StatusCount pending = mock(StatusCount.class);
        when(pending.getStatus()).thenReturn(ReviewStatus.PENDING);
        when(pending.getTotal()).thenReturn(3L);
        StatusCount approved = mock(StatusCount.class);
        when(approved.getStatus()).thenReturn(ReviewStatus.APPROVED);
        when(approved.getTotal()).thenReturn(5L);
        when(reviews.countActiveByStatus()).thenReturn(List.of(pending, approved));

        ModerationStatsResponse stats = service.getStats(ADMIN);

        assertThat(stats).isEqualTo(new ModerationStatsResponse(3, 5, 0, 8));
    }

    @Test
    void approveRecordsWhoAndWhenAndPublishesEvent() {
        Review review = review(ReviewStatus.PENDING);
        when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));

        ReviewResponse response = service.approve(ADMIN, REVIEW_ID);

        assertThat(response.status()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(review.getModeratedBy()).isEqualTo(ADMIN_ID);
        assertThat(review.getModeratedAt()).isEqualTo(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
        assertThat(review.getRejectionReason()).isNull();
        ArgumentCaptor<ReviewModeratedEvent> event = ArgumentCaptor.forClass(ReviewModeratedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue()).isEqualTo(new ReviewModeratedEvent(
                REVIEW_ID, ENROLLMENT_ID, COURSE_ID, "Java Fundamentals", LEARNER_ID,
                ReviewStatus.APPROVED, null, ADMIN_ID, NOW));
    }

    @Test
    void approvingARejectedReviewClearsTheReason() {
        Review review = review(ReviewStatus.REJECTED);
        review.setRejectionReason("Too short");
        when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));

        service.approve(ADMIN, REVIEW_ID);

        assertThat(review.getStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(review.getRejectionReason()).isNull();
    }

    @Test
    void approvingTwiceIs409() {
        when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review(ReviewStatus.APPROVED)));

        Throwable thrown = catchThrowable(() -> service.approve(ADMIN, REVIEW_ID));

        assertThat(thrown).isInstanceOf(InvalidModerationException.class);
        assertCode(thrown, HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void rejectStoresTheTrimmedReasonAndPublishesEvent() {
        Review review = review(ReviewStatus.APPROVED);
        when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));

        ReviewResponse response = service.reject(ADMIN, REVIEW_ID, new RejectReviewRequest("  Contains a phone number  "));

        assertThat(response.status()).isEqualTo(ReviewStatus.REJECTED);
        assertThat(response.rejectionReason()).isEqualTo("Contains a phone number");
        assertThat(review.getModeratedBy()).isEqualTo(ADMIN_ID);
        ArgumentCaptor<ReviewModeratedEvent> event = ArgumentCaptor.forClass(ReviewModeratedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().status()).isEqualTo(ReviewStatus.REJECTED);
        assertThat(event.getValue().reason()).isEqualTo("Contains a phone number");
    }

    @Test
    void rejectNeedsAReasonOfFiveToFiveHundredCharacters() {
        assertCode(catchThrowable(() -> service.reject(ADMIN, REVIEW_ID, new RejectReviewRequest("  no "))),
                HttpStatus.BAD_REQUEST, "INVALID_REASON");
        assertCode(catchThrowable(() -> service.reject(ADMIN, REVIEW_ID, new RejectReviewRequest("x".repeat(501)))),
                HttpStatus.BAD_REQUEST, "INVALID_REASON");
        assertThatThrownBy(() -> service.reject(ADMIN, REVIEW_ID, new RejectReviewRequest(null)))
                .isInstanceOf(InvalidReviewRequestException.class);
    }

    @Test
    void rejectingTwiceIs409AndMissingReviewIs404() {
        when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review(ReviewStatus.REJECTED)));
        when(reviews.findByIdAndActiveTrue(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reject(ADMIN, REVIEW_ID, new RejectReviewRequest("Off topic text")))
                .isInstanceOf(InvalidModerationException.class);
        assertThatThrownBy(() -> service.approve(ADMIN, 999L)).isInstanceOf(ReviewNotFoundException.class);
    }
}
