package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.CreateReviewRequest;
import com.revature.lms.review.application.dto.ModerateReviewRequest;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.dto.UpdateReviewRequest;
import com.revature.lms.review.application.service.EnrollmentGateway.EnrollmentInfo;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.exception.DuplicateReviewException;
import com.revature.lms.review.exception.EnrollmentNotFoundException;
import com.revature.lms.review.exception.InvalidModerationException;
import com.revature.lms.review.exception.InvalidRatingException;
import com.revature.lms.review.exception.ReviewNotEligibleException;
import com.revature.lms.review.exception.ReviewNotFoundException;
import com.revature.lms.review.repository.ReviewRepository;
import com.revature.lms.review.repository.ReviewRepository.RatingSummaryView;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final Long LEARNER_ID = 7L;
    private static final Long OTHER_USER_ID = 99L;
    private static final Long ADMIN_ID = 1L;
    private static final Long ENROLLMENT_ID = 100L;
    private static final Long COURSE_ID = 20L;
    private static final Long REVIEW_ID = 500L;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private EnrollmentGateway enrollmentGateway;

    @InjectMocks
    private ReviewService reviewService;

    private static EnrollmentInfo completedEnrollment() {
        return new EnrollmentInfo(ENROLLMENT_ID, LEARNER_ID, COURSE_ID, "COMPLETED", OffsetDateTime.now().minusDays(1));
    }

    private static EnrollmentInfo unfinishedEnrollment() {
        return new EnrollmentInfo(ENROLLMENT_ID, LEARNER_ID, COURSE_ID, "ACTIVE", null);
    }

    private static Review existingReview(ReviewStatus status) {
        return Review.builder()
                .id(REVIEW_ID)
                .enrollmentId(ENROLLMENT_ID)
                .rating(4L)
                .comment("Good course")
                .status(status)
                .active(true)
                .build();
    }

    @Nested
    class CreateReview {

        @Test
        void completedEnrollmentOwnerCanReviewAndReviewStartsPending() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviewRepository.existsByEnrollmentId(ENROLLMENT_ID)).thenReturn(false);
            when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> {
                Review saved = inv.getArgument(0);
                saved.setId(REVIEW_ID);
                return saved;
            });

            ReviewResponse response = reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 5, "  Great content  "));

            assertThat(response.reviewId()).isEqualTo(REVIEW_ID);
            assertThat(response.rating()).isEqualTo(5);
            assertThat(response.comment()).isEqualTo("Great content");
            assertThat(response.status()).isEqualTo(ReviewStatus.PENDING);
        }

        @Test
        void blankCommentIsStoredAsNull() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviewRepository.existsByEnrollmentId(ENROLLMENT_ID)).thenReturn(false);
            when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));

            ReviewResponse response = reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 3, "   "));

            assertThat(response.comment()).isNull();
        }

        @Test
        void missingEnrollmentIsNotFound() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 5, null)))
                    .isInstanceOf(EnrollmentNotFoundException.class);
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void someoneElsesEnrollmentIsForbidden() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            assertThatThrownBy(() -> reviewService.createReview(OTHER_USER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 5, null)))
                    .isInstanceOf(ReviewNotEligibleException.class);
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void unfinishedCourseIsForbidden() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(unfinishedEnrollment()));

            assertThatThrownBy(() -> reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 5, null)))
                    .isInstanceOf(ReviewNotEligibleException.class)
                    .hasMessageContaining("completing");
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void secondReviewForSameEnrollmentIsConflict() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviewRepository.existsByEnrollmentId(ENROLLMENT_ID)).thenReturn(true);

            assertThatThrownBy(() -> reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 5, null)))
                    .isInstanceOf(DuplicateReviewException.class);
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void ratingOutsideOneToFiveIsRejected() {
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviewRepository.existsByEnrollmentId(ENROLLMENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 6, null)))
                    .isInstanceOf(InvalidRatingException.class);
            assertThatThrownBy(() -> reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, 0, null)))
                    .isInstanceOf(InvalidRatingException.class);
            assertThatThrownBy(() -> reviewService.createReview(LEARNER_ID,
                    new CreateReviewRequest(ENROLLMENT_ID, null, null)))
                    .isInstanceOf(InvalidRatingException.class);
        }
    }

    @Nested
    class ReadReviews {

        @Test
        void getReviewReturnsActiveReview() {
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID))
                    .thenReturn(Optional.of(existingReview(ReviewStatus.APPROVED)));

            assertThat(reviewService.getReview(REVIEW_ID).reviewId()).isEqualTo(REVIEW_ID);
        }

        @Test
        void getReviewThatIsMissingOrDeletedIsNotFound() {
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reviewService.getReview(REVIEW_ID))
                    .isInstanceOf(ReviewNotFoundException.class);
        }

        @Test
        void courseReviewsComeFromApprovedQuery() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<Review> page = new PageImpl<>(List.of(existingReview(ReviewStatus.APPROVED)), pageable, 1);
            when(reviewRepository.findApprovedByCourseId(COURSE_ID, pageable)).thenReturn(page);

            Page<ReviewResponse> result = reviewService.getApprovedReviewsForCourse(COURSE_ID, pageable);

            assertThat(result.getTotalElements()).isEqualTo(1);
            assertThat(result.getContent().get(0).status()).isEqualTo(ReviewStatus.APPROVED);
        }

        @Test
        void pendingQueueComesFromPendingQuery() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<Review> page = new PageImpl<>(List.of(existingReview(ReviewStatus.PENDING)), pageable, 1);
            when(reviewRepository.findPendingForModeration(pageable)).thenReturn(page);

            assertThat(reviewService.getPendingReviews(pageable).getContent())
                    .extracting(ReviewResponse::status)
                    .containsExactly(ReviewStatus.PENDING);
        }
    }

    @Nested
    class UpdateReview {

        @Test
        void ownerCanEditAndReviewGoesBackToPending() {
            Review review = existingReview(ReviewStatus.APPROVED);
            review.setModeratedBy(ADMIN_ID);
            review.setModeratedAt(OffsetDateTime.now());
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));
            when(reviewRepository.save(review)).thenReturn(review);

            ReviewResponse response = reviewService.updateReview(LEARNER_ID, REVIEW_ID,
                    new UpdateReviewRequest(2, "Changed my mind"));

            assertThat(response.rating()).isEqualTo(2);
            assertThat(response.comment()).isEqualTo("Changed my mind");
            assertThat(response.status()).isEqualTo(ReviewStatus.PENDING);
            assertThat(review.getModeratedBy()).isNull();
            assertThat(review.getModeratedAt()).isNull();
        }

        @Test
        void nonOwnerCannotEdit() {
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID))
                    .thenReturn(Optional.of(existingReview(ReviewStatus.APPROVED)));
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            assertThatThrownBy(() -> reviewService.updateReview(OTHER_USER_ID, REVIEW_ID,
                    new UpdateReviewRequest(1, "Spam")))
                    .isInstanceOf(ReviewNotEligibleException.class);
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void editIsForbiddenWhenEnrollmentNoLongerExists() {
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID))
                    .thenReturn(Optional.of(existingReview(ReviewStatus.APPROVED)));
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reviewService.updateReview(LEARNER_ID, REVIEW_ID,
                    new UpdateReviewRequest(3, null)))
                    .isInstanceOf(ReviewNotEligibleException.class);
        }

        @Test
        void editingMissingReviewIsNotFound() {
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reviewService.updateReview(LEARNER_ID, REVIEW_ID,
                    new UpdateReviewRequest(3, null)))
                    .isInstanceOf(ReviewNotFoundException.class);
        }
    }

    @Nested
    class ModerateReview {

        @Test
        void adminCanApprove() {
            Review review = existingReview(ReviewStatus.PENDING);
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));
            when(reviewRepository.save(review)).thenReturn(review);

            ReviewResponse response = reviewService.moderateReview(ADMIN_ID, REVIEW_ID,
                    new ModerateReviewRequest(ReviewStatus.APPROVED));

            assertThat(response.status()).isEqualTo(ReviewStatus.APPROVED);
            assertThat(review.getModeratedBy()).isEqualTo(ADMIN_ID);
            assertThat(review.getModeratedAt()).isNotNull();
        }

        @Test
        void adminCanReject() {
            Review review = existingReview(ReviewStatus.PENDING);
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));
            when(reviewRepository.save(review)).thenReturn(review);

            assertThat(reviewService.moderateReview(ADMIN_ID, REVIEW_ID,
                    new ModerateReviewRequest(ReviewStatus.REJECTED)).status())
                    .isEqualTo(ReviewStatus.REJECTED);
        }

        @Test
        void pendingIsNotAValidDecision() {
            assertThatThrownBy(() -> reviewService.moderateReview(ADMIN_ID, REVIEW_ID,
                    new ModerateReviewRequest(ReviewStatus.PENDING)))
                    .isInstanceOf(InvalidModerationException.class);
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void nullDecisionIsRejected() {
            assertThatThrownBy(() -> reviewService.moderateReview(ADMIN_ID, REVIEW_ID,
                    new ModerateReviewRequest(null)))
                    .isInstanceOf(InvalidModerationException.class);
        }
    }

    @Nested
    class DeleteReview {

        @Test
        void ownerSoftDeletes() {
            Review review = existingReview(ReviewStatus.APPROVED);
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            reviewService.deleteReview(LEARNER_ID, false, REVIEW_ID);

            ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
            verify(reviewRepository).save(saved.capture());
            assertThat(saved.getValue().isActive()).isFalse();
            verify(reviewRepository, never()).delete(any());
        }

        @Test
        void adminCanDeleteAnyReviewWithoutOwnershipCheck() {
            Review review = existingReview(ReviewStatus.APPROVED);
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID)).thenReturn(Optional.of(review));

            reviewService.deleteReview(ADMIN_ID, true, REVIEW_ID);

            assertThat(review.isActive()).isFalse();
            verify(enrollmentGateway, never()).findById(any());
        }

        @Test
        void otherLearnerCannotDelete() {
            when(reviewRepository.findByIdAndActiveTrue(REVIEW_ID))
                    .thenReturn(Optional.of(existingReview(ReviewStatus.APPROVED)));
            when(enrollmentGateway.findById(ENROLLMENT_ID)).thenReturn(Optional.of(completedEnrollment()));

            assertThatThrownBy(() -> reviewService.deleteReview(OTHER_USER_ID, false, REVIEW_ID))
                    .isInstanceOf(ReviewNotEligibleException.class);
            verify(reviewRepository, never()).save(any());
        }
    }

    @Nested
    class RatingSummary {

        @Test
        void averageIsRoundedToOneDecimal() {
            when(reviewRepository.summarizeByCourseId(COURSE_ID)).thenReturn(view(4.3333, 3L));

            RatingSummaryResponse summary = reviewService.getRatingSummary(COURSE_ID);

            assertThat(summary.courseId()).isEqualTo(COURSE_ID);
            assertThat(summary.averageRating()).isEqualTo(4.3);
            assertThat(summary.reviewCount()).isEqualTo(3L);
        }

        @Test
        void courseWithNoReviewsReturnsZero() {
            when(reviewRepository.summarizeByCourseId(COURSE_ID)).thenReturn(view(null, null));

            RatingSummaryResponse summary = reviewService.getRatingSummary(COURSE_ID);

            assertThat(summary.averageRating()).isZero();
            assertThat(summary.reviewCount()).isZero();
        }

        @Test
        void nullViewReturnsZero() {
            when(reviewRepository.summarizeByCourseId(COURSE_ID)).thenReturn(null);

            assertThat(reviewService.getRatingSummary(COURSE_ID).reviewCount()).isZero();
        }

        private RatingSummaryView view(Double average, Long count) {
            return new RatingSummaryView() {
                @Override
                public Double getAverageRating() {
                    return average;
                }

                @Override
                public Long getReviewCount() {
                    return count;
                }
            };
        }
    }

    @Test
    void enrollmentInfoKnowsWhenCourseIsCompleted() {
        assertThat(completedEnrollment().isCompleted()).isTrue();
        assertThat(unfinishedEnrollment().isCompleted()).isFalse();
    }
}
