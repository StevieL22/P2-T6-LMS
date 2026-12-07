package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.PublicReviewResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.dto.EligibleEnrolmentResponse;
import com.revature.lms.review.application.service.EnrollmentGateway.LearnerEnrollment;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.event.ReviewSubmittedEvent;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.DuplicateReviewException;
import com.revature.lms.review.exception.EnrollmentNotFoundException;
import com.revature.lms.review.exception.InvalidRatingException;
import com.revature.lms.review.exception.InvalidReviewRequestException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.exception.ReviewException;
import com.revature.lms.review.exception.ReviewNotEligibleException;
import com.revature.lms.review.exception.ReviewNotFoundException;
import com.revature.lms.review.repository.ReviewRepository;
import com.revature.lms.review.repository.ReviewRepository.RatingCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.revature.lms.review.ReviewFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviews;
    @Mock
    private EnrollmentGateway enrollments;
    @Mock
    private CourseGateway courses;
    @Mock
    private ReviewerDirectory reviewers;
    @Mock
    private ApplicationEventPublisher events;

    private ReviewService service;

    @BeforeEach
    void setUp() {
        service = new ReviewService(reviews, enrollments, courses, reviewers, events, CLOCK);
        lenient().when(courses.findNames(anyCollection())).thenReturn(Map.of(COURSE_ID, "Java Fundamentals"));
        lenient().when(reviewers.displayNames(anyCollection())).thenReturn(Map.of(LEARNER_ID, "Leo L."));
        lenient().when(reviews.saveAndFlush(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId(REVIEW_ID);
            }
            return r;
        });
    }

    private static void assertCode(Throwable thrown, HttpStatus status, String code) {
        ReviewException ex = (ReviewException) thrown;
        assertThat(ex.getStatus()).isEqualTo(status);
        assertThat(ex.getCode()).isEqualTo(code);
    }

    @Nested
    class CreateReview {

        @Test
        void completedLearnerCreatesAPendingReviewCopiedFromTheEnrolment() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviews.findByEnrollmentId(ENROLLMENT_ID)).thenReturn(Optional.empty());

            ReviewResponse response = service.createReview(LEARNER, ENROLLMENT_ID, request(5, "  Clear explanations and great labs.  "));

            ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
            verify(reviews).saveAndFlush(saved.capture());
            Review review = saved.getValue();
            assertThat(review.getEnrollmentId()).isEqualTo(ENROLLMENT_ID);
            assertThat(review.getCourseId()).isEqualTo(COURSE_ID);
            assertThat(review.getUserId()).isEqualTo(LEARNER_ID);
            assertThat(review.getRating()).isEqualTo(5L);
            assertThat(review.getComment()).isEqualTo("Clear explanations and great labs.");
            assertThat(review.getStatus()).isEqualTo(ReviewStatus.PENDING);
            assertThat(review.isActive()).isTrue();

            assertThat(response.reviewId()).isEqualTo(REVIEW_ID);
            assertThat(response.enrolmentId()).isEqualTo(ENROLLMENT_ID);
            assertThat(response.courseName()).isEqualTo("Java Fundamentals");
            assertThat(response.reviewerName()).isEqualTo("Leo L.");
            assertThat(response.status()).isEqualTo(ReviewStatus.PENDING);
        }

        @Test
        void publishesReviewSubmittedEvent() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviews.findByEnrollmentId(ENROLLMENT_ID)).thenReturn(Optional.empty());

            service.createReview(LEARNER, ENROLLMENT_ID, goodRequest());

            ArgumentCaptor<ReviewSubmittedEvent> event = ArgumentCaptor.forClass(ReviewSubmittedEvent.class);
            verify(events).publishEvent(event.capture());
            assertThat(event.getValue()).isEqualTo(new ReviewSubmittedEvent(
                    REVIEW_ID, ENROLLMENT_ID, COURSE_ID, LEARNER_ID, 5, false, NOW));
        }

        @Test
        void onlyLearnersCanWriteReviews() {
            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(TRAINER, ENROLLMENT_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(ReviewAccessDeniedException.class);
            assertCode(thrown, HttpStatus.FORBIDDEN, "ROLE_NOT_ALLOWED");
            verifyNoInteractions(enrollments, reviews);
        }

        @Test
        void missingEnrolmentIs404() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.empty());

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(EnrollmentNotFoundException.class);
            assertCode(thrown, HttpStatus.NOT_FOUND, "ENROLMENT_NOT_FOUND");
        }

        @Test
        void someoneElsesEnrolmentIs403() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(OTHER_LEARNER, ENROLLMENT_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(ReviewNotEligibleException.class);
            assertCode(thrown, HttpStatus.FORBIDDEN, "NOT_ENROLMENT_OWNER");
            verify(reviews, never()).saveAndFlush(any());
        }

        @Test
        void unfinishedCourseIs403() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(activeEnrollment()));

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(ReviewNotEligibleException.class);
            assertCode(thrown, HttpStatus.FORBIDDEN, "ENROLMENT_NOT_COMPLETED");
        }

        @Test
        void secondReviewForTheSameEnrolmentIs409() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviews.findByEnrollmentId(ENROLLMENT_ID)).thenReturn(Optional.of(review(ReviewStatus.PENDING)));

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(DuplicateReviewException.class);
            assertCode(thrown, HttpStatus.CONFLICT, "DUPLICATE_REVIEW");
            verify(reviews, never()).saveAndFlush(any());
        }

        @Test
        void raceOnTheUniqueConstraintIsAlso409() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviews.findByEnrollmentId(ENROLLMENT_ID)).thenReturn(Optional.empty());
            when(reviews.saveAndFlush(any(Review.class))).thenThrow(new DataIntegrityViolationException("uq_enrollment_id"));

            assertThatThrownBy(() -> service.createReview(LEARNER, ENROLLMENT_ID, goodRequest()))
                    .isInstanceOf(DuplicateReviewException.class);
        }

        @Test
        void aDeletedReviewIsReusedSoTheLearnerCanReviewAgain() {
            Review deleted = review(ReviewStatus.REJECTED);
            deleted.setActive(false);
            deleted.setRejectionReason("Off topic");
            deleted.setModeratedBy(ADMIN_ID);
            deleted.setModeratedAt(OffsetDateTime.parse("2026-11-22T09:00:00Z"));
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviews.findByEnrollmentId(ENROLLMENT_ID)).thenReturn(Optional.of(deleted));

            ReviewResponse response = service.createReview(LEARNER, ENROLLMENT_ID, request(2, "Second try at this review."));

            assertThat(response.reviewId()).isEqualTo(REVIEW_ID);
            assertThat(deleted.isActive()).isTrue();
            assertThat(deleted.getStatus()).isEqualTo(ReviewStatus.PENDING);
            assertThat(deleted.getRating()).isEqualTo(2L);
            assertThat(deleted.getComment()).isEqualTo("Second try at this review.");
            assertThat(deleted.getRejectionReason()).isNull();
            assertThat(deleted.getModeratedBy()).isNull();
            assertThat(deleted.getModeratedAt()).isNull();
        }

        @Test
        void ratingOutsideOneToFiveIs400EvenWithoutTheController() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, request(6, "Clear explanations and great labs.")));

            assertThat(thrown).isInstanceOf(InvalidRatingException.class);
            assertCode(thrown, HttpStatus.BAD_REQUEST, "INVALID_RATING");
            assertThatThrownBy(() -> service.createReview(LEARNER, ENROLLMENT_ID, new com.revature.lms.review.application.dto.ReviewRequest(null, "Clear explanations and great labs.")))
                    .isInstanceOf(InvalidRatingException.class);
        }

        @Test
        void commentMustBeTenToOneThousandCharactersAfterTrimming() {
            when(enrollments.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            Throwable tooShort = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, request(4, "   short   ")));
            Throwable tooLong = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, request(4, "x".repeat(1001))));
            Throwable missing = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.createReview(LEARNER, ENROLLMENT_ID, request(4, null)));

            assertThat(tooShort).isInstanceOf(InvalidReviewRequestException.class);
            assertCode(tooShort, HttpStatus.BAD_REQUEST, "INVALID_COMMENT");
            assertThat(tooLong).isInstanceOf(InvalidReviewRequestException.class);
            assertThat(missing).isInstanceOf(InvalidReviewRequestException.class);
        }
    }

    @Nested
    class UpdateReview {

        @Test
        void ownerEditGoesBackToPendingAndClearsTheModeration() {
            Review approved = review(ReviewStatus.APPROVED);
            approved.setModeratedBy(ADMIN_ID);
            approved.setModeratedAt(OffsetDateTime.parse("2026-11-22T09:00:00Z"));
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(approved));

            ReviewResponse response = service.updateReview(LEARNER, REVIEW_ID, request(3, "Updated: good but too fast."));

            assertThat(response.status()).isEqualTo(ReviewStatus.PENDING);
            assertThat(approved.getRating()).isEqualTo(3L);
            assertThat(approved.getComment()).isEqualTo("Updated: good but too fast.");
            assertThat(approved.getModeratedBy()).isNull();
            assertThat(approved.getModeratedAt()).isNull();
            ArgumentCaptor<ReviewSubmittedEvent> event = ArgumentCaptor.forClass(ReviewSubmittedEvent.class);
            verify(events).publishEvent(event.capture());
            assertThat(event.getValue().resubmitted()).isTrue();
        }

        @Test
        void editingARejectedReviewClearsTheReason() {
            Review rejected = review(ReviewStatus.REJECTED);
            rejected.setRejectionReason("Contains a phone number");
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(rejected));

            service.updateReview(LEARNER, REVIEW_ID, request(4, "Fixed version without contact details."));

            assertThat(rejected.getRejectionReason()).isNull();
            assertThat(rejected.getStatus()).isEqualTo(ReviewStatus.PENDING);
        }

        @Test
        void anotherLearnerCannotEdit() {
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review(ReviewStatus.PENDING)));

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.updateReview(OTHER_LEARNER, REVIEW_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(ReviewAccessDeniedException.class);
            assertCode(thrown, HttpStatus.FORBIDDEN, "NOT_REVIEW_OWNER");
        }

        @Test
        void adminCannotEditALearnersWords() {
            assertThatThrownBy(() -> service.updateReview(ADMIN, REVIEW_ID, goodRequest()))
                    .isInstanceOf(ReviewAccessDeniedException.class);
        }

        @Test
        void missingOrDeletedReviewIs404() {
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.empty());

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.updateReview(LEARNER, REVIEW_ID, goodRequest()));

            assertThat(thrown).isInstanceOf(ReviewNotFoundException.class);
            assertCode(thrown, HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND");
        }
    }

    @Nested
    class DeleteReview {

        @Test
        void ownerSoftDeletes() {
            Review review = review(ReviewStatus.APPROVED);
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));

            service.deleteReview(LEARNER, REVIEW_ID);

            assertThat(review.isActive()).isFalse();
            verify(reviews).save(review);
            verify(reviews, never()).delete(any());
        }

        @Test
        void adminCanSoftDeleteAnyReview() {
            Review review = review(ReviewStatus.APPROVED);
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));

            service.deleteReview(ADMIN, REVIEW_ID);

            assertThat(review.isActive()).isFalse();
        }

        @Test
        void otherLearnerOrTrainerCannotDelete() {
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review(ReviewStatus.APPROVED)));

            assertThatThrownBy(() -> service.deleteReview(OTHER_LEARNER, REVIEW_ID)).isInstanceOf(ReviewAccessDeniedException.class);
            assertThatThrownBy(() -> service.deleteReview(TRAINER, REVIEW_ID)).isInstanceOf(ReviewAccessDeniedException.class);
        }

        @Test
        void deletingTwiceIs404() {
            when(reviews.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteReview(LEARNER, REVIEW_ID)).isInstanceOf(ReviewNotFoundException.class);
        }
    }

    @Nested
    class LearnerLists {

        @Test
        void myReviewsShowEveryStatusWithCourseNameAndReason() {
            Review rejected = review(ReviewStatus.REJECTED);
            rejected.setRejectionReason("Off topic");
            when(reviews.findByUserIdAndActiveTrueOrderByCreatedAtDesc(LEARNER_ID)).thenReturn(List.of(rejected));

            List<ReviewResponse> mine = service.getMyReviews(LEARNER);

            assertThat(mine).hasSize(1);
            assertThat(mine.getFirst().courseName()).isEqualTo("Java Fundamentals");
            assertThat(mine.getFirst().status()).isEqualTo(ReviewStatus.REJECTED);
            assertThat(mine.getFirst().rejectionReason()).isEqualTo("Off topic");
        }

        @Test
        void myReviewsAreForLearnersOnly() {
            assertThatThrownBy(() -> service.getMyReviews(ADMIN)).isInstanceOf(ReviewAccessDeniedException.class);
        }

        @Test
        void eligibleListShowsEveryEnrolmentWithItsTrainerAndWhetherItCanBeReviewed() {
            OffsetDateTime done = OffsetDateTime.parse("2026-11-20T10:00:00Z");
            when(enrollments.findByUser(LEARNER_ID)).thenReturn(List.of(
                    new LearnerEnrollment(13L, 3L, "React Basics", OTHER_TRAINER_ID, "COMPLETED", done),
                    new LearnerEnrollment(ENROLLMENT_ID, COURSE_ID, "Java Fundamentals", TRAINER_ID, "COMPLETED", done),
                    new LearnerEnrollment(12L, 2L, "Spring Boot APIs", TRAINER_ID, "ACTIVE", null)));
            when(reviews.findByUserIdAndActiveTrueOrderByCreatedAtDesc(LEARNER_ID)).thenReturn(List.of(review(ReviewStatus.APPROVED)));
            when(reviewers.displayNames(anyCollection())).thenReturn(Map.of(OTHER_TRAINER_ID, "Omar T.", TRAINER_ID, "Tara T."));

            List<EligibleEnrolmentResponse> list = service.getEligibleEnrolments(LEARNER);

            assertThat(list).containsExactly(
                    new EligibleEnrolmentResponse(13L, 3L, "React Basics", "Omar T.", "COMPLETED", done, true, null, null),
                    new EligibleEnrolmentResponse(ENROLLMENT_ID, COURSE_ID, "Java Fundamentals", "Tara T.", "COMPLETED", done,
                            false, REVIEW_ID, ReviewStatus.APPROVED),
                    new EligibleEnrolmentResponse(12L, 2L, "Spring Boot APIs", "Tara T.", "ACTIVE", null, false, null, null));
        }

        @Test
        void eligibleListUsesOneNameLookupForAllTrainers() {
            when(enrollments.findByUser(LEARNER_ID)).thenReturn(List.of(
                    new LearnerEnrollment(ENROLLMENT_ID, COURSE_ID, "Java Fundamentals", TRAINER_ID, "COMPLETED", null),
                    new LearnerEnrollment(12L, 2L, "Spring Boot APIs", TRAINER_ID, "ACTIVE", null)));
            when(reviews.findByUserIdAndActiveTrueOrderByCreatedAtDesc(LEARNER_ID)).thenReturn(List.of());
            when(reviewers.displayNames(anyCollection())).thenReturn(Map.of());

            List<EligibleEnrolmentResponse> list = service.getEligibleEnrolments(LEARNER);

            verify(reviewers).displayNames(List.of(TRAINER_ID));
            assertThat(list.getFirst().canReview()).isTrue();
            assertThat(list.getFirst().trainerName()).isEqualTo("Trainer");
        }

        @Test
        void eligibleListIsForLearnersOnly() {
            assertThatThrownBy(() -> service.getEligibleEnrolments(TRAINER)).isInstanceOf(ReviewAccessDeniedException.class);
            verifyNoInteractions(enrollments);
        }
    }

    @Nested
    class CourseReviews {

        @Test
        void listsApprovedReviewsNewestFirstByDefault() {
            when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
            Review approved = review(ReviewStatus.APPROVED);
            when(reviews.findByCourseIdAndStatusAndActiveTrue(eq(COURSE_ID), eq(ReviewStatus.APPROVED), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(approved), PageRequest.of(0, 10), 1));

            PageResponse<PublicReviewResponse> page = service.getCourseReviews(COURSE_ID, null, 0, 10);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(reviews).findByCourseIdAndStatusAndActiveTrue(eq(COURSE_ID), eq(ReviewStatus.APPROVED), pageable.capture());
            assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
            assertThat(page.totalElements()).isEqualTo(1);
            assertThat(page.content().getFirst()).isEqualTo(new PublicReviewResponse(
                    REVIEW_ID, 4, "Solid course with useful exercises.", "Leo L.",
                    approved.getCreatedAt(), approved.getUpdatedAt()));
        }

        @Test
        void highestAndLowestSortByRating() {
            when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
            when(reviews.findByCourseIdAndStatusAndActiveTrue(eq(COURSE_ID), eq(ReviewStatus.APPROVED), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            service.getCourseReviews(COURSE_ID, "highest", 0, 10);
            service.getCourseReviews(COURSE_ID, "LOWEST", 1, 5);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(reviews, org.mockito.Mockito.times(2))
                    .findByCourseIdAndStatusAndActiveTrue(eq(COURSE_ID), eq(ReviewStatus.APPROVED), pageable.capture());
            assertThat(pageable.getAllValues().get(0).getSort().getOrderFor("rating").getDirection()).isEqualTo(Sort.Direction.DESC);
            assertThat(pageable.getAllValues().get(1).getSort().getOrderFor("rating").getDirection()).isEqualTo(Sort.Direction.ASC);
            assertThat(pageable.getAllValues().get(1).getPageNumber()).isEqualTo(1);
            assertThat(pageable.getAllValues().get(1).getPageSize()).isEqualTo(5);
        }

        @Test
        void unknownSortOrBadPagingIs400() {
            Throwable badSort = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.getCourseReviews(COURSE_ID, "funniest", 0, 10));
            Throwable badPage = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.getCourseReviews(COURSE_ID, null, -1, 10));
            Throwable bigPage = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.getCourseReviews(COURSE_ID, null, 0, 51));

            assertCode(badSort, HttpStatus.BAD_REQUEST, "INVALID_SORT");
            assertCode(badPage, HttpStatus.BAD_REQUEST, "INVALID_PAGE");
            assertCode(bigPage, HttpStatus.BAD_REQUEST, "INVALID_PAGE");
        }

        @Test
        void unknownCourseIs404() {
            when(courses.findById(99L)).thenReturn(Optional.empty());

            Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.getCourseReviews(99L, null, 0, 10));

            assertThat(thrown).isInstanceOf(CourseNotFoundException.class);
            assertCode(thrown, HttpStatus.NOT_FOUND, "COURSE_NOT_FOUND");
        }
    }

    @Nested
    class Summary {

        private RatingCount count(long rating, long total) {
            RatingCount row = mock(RatingCount.class);
            lenient().when(row.getCourseId()).thenReturn(COURSE_ID);
            lenient().when(row.getRating()).thenReturn(rating);
            lenient().when(row.getTotal()).thenReturn(total);
            return row;
        }

        @Test
        void averageToOneDecimalCountAndStarBreakdown() {
            when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
            List<RatingCount> rows = List.of(count(5, 2), count(4, 1));
            when(reviews.countApprovedRatings(List.of(COURSE_ID))).thenReturn(rows);

            RatingSummaryResponse summary = service.getRatingSummary(COURSE_ID);

            assertThat(summary.courseId()).isEqualTo(COURSE_ID);
            assertThat(summary.courseName()).isEqualTo("Java Fundamentals");
            assertThat(summary.averageRating()).isEqualTo(4.7);
            assertThat(summary.reviewCount()).isEqualTo(3);
            assertThat(summary.ratingCounts()).containsExactly(
                    Map.entry(5, 2L), Map.entry(4, 1L), Map.entry(3, 0L), Map.entry(2, 0L), Map.entry(1, 0L));
        }

        @Test
        void courseWithoutReviewsHasZeroAverage() {
            when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
            when(reviews.countApprovedRatings(List.of(COURSE_ID))).thenReturn(List.of());

            RatingSummaryResponse summary = service.getRatingSummary(COURSE_ID);

            assertThat(summary.averageRating()).isEqualTo(0.0);
            assertThat(summary.reviewCount()).isZero();
        }

        @Test
        void unknownCourseIs404() {
            when(courses.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getRatingSummary(99L)).isInstanceOf(CourseNotFoundException.class);
        }
    }
}
