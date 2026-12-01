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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/**
 * M5 business rules:
 * - only the learner who owns a COMPLETED enrolment can review it
 * - one review per enrolment (409 on duplicates)
 * - rating 1-5
 * - new and edited reviews are PENDING until an admin approves or rejects them
 * - only APPROVED, active reviews are public and counted in the rating summary
 * - delete is a soft delete (is_active = false), allowed for the owner or an admin
 */
@Service
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final EnrollmentGateway enrollmentGateway;

    public ReviewService(ReviewRepository reviewRepository, EnrollmentGateway enrollmentGateway) {
        this.reviewRepository = reviewRepository;
        this.enrollmentGateway = enrollmentGateway;
    }

    @Transactional
    public ReviewResponse createReview(Long requesterId, CreateReviewRequest request) {
        EnrollmentInfo enrollment = enrollmentGateway.findById(request.enrollmentId())
                .orElseThrow(() -> new EnrollmentNotFoundException(
                        "Enrollment " + request.enrollmentId() + " not found"));

        if (!enrollment.userId().equals(requesterId)) {
            throw new ReviewNotEligibleException("You can only review your own enrollments");
        }
        if (!enrollment.isCompleted()) {
            throw new ReviewNotEligibleException("You can review a course only after completing it");
        }
        if (reviewRepository.existsByEnrollmentId(request.enrollmentId())) {
            throw new DuplicateReviewException("This enrollment has already been reviewed");
        }

        Review review = Review.builder()
                .enrollmentId(request.enrollmentId())
                .rating(validRating(request.rating()))
                .comment(trimToNull(request.comment()))
                .status(ReviewStatus.PENDING)
                .active(true)
                .build();
        return ReviewResponse.from(reviewRepository.save(review));
    }

    public ReviewResponse getReview(Long reviewId) {
        return ReviewResponse.from(findActive(reviewId));
    }

    public Page<ReviewResponse> getApprovedReviewsForCourse(Long courseId, Pageable pageable) {
        return reviewRepository.findApprovedByCourseId(courseId, pageable).map(ReviewResponse::from);
    }

    public Page<ReviewResponse> getPendingReviews(Pageable pageable) {
        return reviewRepository.findPendingForModeration(pageable).map(ReviewResponse::from);
    }

    @Transactional
    public ReviewResponse updateReview(Long requesterId, Long reviewId, UpdateReviewRequest request) {
        Review review = findActive(reviewId);
        requireOwner(requesterId, review);

        review.setRating(validRating(request.rating()));
        review.setComment(trimToNull(request.comment()));
        // An edited review must be checked again before it is public
        review.setStatus(ReviewStatus.PENDING);
        review.setModeratedBy(null);
        review.setModeratedAt(null);
        return ReviewResponse.from(reviewRepository.save(review));
    }

    /** Admin only. The controller must restrict this endpoint to the ADMIN role. */
    @Transactional
    public ReviewResponse moderateReview(Long adminId, Long reviewId, ModerateReviewRequest request) {
        ReviewStatus decision = request.decision();
        if (decision != ReviewStatus.APPROVED && decision != ReviewStatus.REJECTED) {
            throw new InvalidModerationException("Decision must be APPROVED or REJECTED");
        }
        Review review = findActive(reviewId);
        review.setStatus(decision);
        review.setModeratedBy(adminId);
        review.setModeratedAt(OffsetDateTime.now());
        return ReviewResponse.from(reviewRepository.save(review));
    }

    /** Soft delete: the owner or an admin can remove a review. */
    @Transactional
    public void deleteReview(Long requesterId, boolean requesterIsAdmin, Long reviewId) {
        Review review = findActive(reviewId);
        if (!requesterIsAdmin) {
            requireOwner(requesterId, review);
        }
        review.setActive(false);
        reviewRepository.save(review);
    }

    public RatingSummaryResponse getRatingSummary(Long courseId) {
        RatingSummaryView view = reviewRepository.summarizeByCourseId(courseId);
        double average = view == null || view.getAverageRating() == null ? 0.0 : view.getAverageRating();
        long count = view == null || view.getReviewCount() == null ? 0L : view.getReviewCount();
        return new RatingSummaryResponse(courseId, Math.round(average * 10.0) / 10.0, count);
    }

    private Review findActive(Long reviewId) {
        return reviewRepository.findByIdAndActiveTrue(reviewId)
                .orElseThrow(() -> new ReviewNotFoundException("Review " + reviewId + " not found"));
    }

    private void requireOwner(Long requesterId, Review review) {
        Long ownerId = enrollmentGateway.findById(review.getEnrollmentId())
                .map(EnrollmentInfo::userId)
                .orElse(null);
        if (ownerId == null || !ownerId.equals(requesterId)) {
            throw new ReviewNotEligibleException("You can only change your own review");
        }
    }

    /** Backs up the DTO validation, so the rule holds even if the service is called directly. */
    private static Long validRating(Integer rating) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new InvalidRatingException("rating must be between 1 and 5");
        }
        return rating.longValue();
    }

    private static String trimToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
