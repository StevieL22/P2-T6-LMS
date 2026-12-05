package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.PublicReviewResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.dto.ReviewRequest;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.dto.EligibleEnrolmentResponse;
import com.revature.lms.review.application.mapper.ReviewMapper;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.application.service.EnrollmentGateway.EnrollmentInfo;
import com.revature.lms.review.config.ReviewConfig;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.event.ReviewSubmittedEvent;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.DuplicateReviewException;
import com.revature.lms.review.exception.EnrollmentNotFoundException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.exception.ReviewNotEligibleException;
import com.revature.lms.review.exception.ReviewNotFoundException;
import com.revature.lms.review.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Learner and public review rules (FR-M5-01..07):
 * - only the LEARNER who owns a COMPLETED enrolment can review it; one review per enrolment (409)
 * - rating 1-5, comment 10-1000 characters (trimmed)
 * - new and edited reviews are PENDING until an admin approves or rejects them
 * - delete is a soft delete (owner or admin); a deleted review's row is reused if the learner reviews again
 * - only APPROVED, active reviews are public and counted in the rating summary
 */
@Service
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviews;
    private final EnrollmentGateway enrollments;
    private final CourseGateway courses;
    private final ReviewerDirectory reviewers;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, EnrollmentGateway enrollments, CourseGateway courses,
                         ReviewerDirectory reviewers, ApplicationEventPublisher events,
                         @Qualifier(ReviewConfig.CLOCK) Clock clock) {
        this.reviews = reviews;
        this.enrollments = enrollments;
        this.courses = courses;
        this.reviewers = reviewers;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public ReviewResponse createReview(ReviewActor actor, Long enrolmentId, ReviewRequest request) {
        ReviewRules.requireLearner(actor, "write reviews");
        EnrollmentInfo enrolment = enrollments.findById(enrolmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrolmentId));
        if (!enrolment.userId().equals(actor.userId())) {
            throw new ReviewNotEligibleException("NOT_ENROLMENT_OWNER", "You can only review your own enrolments");
        }
        if (!enrolment.isCompleted()) {
            throw new ReviewNotEligibleException("ENROLMENT_NOT_COMPLETED", "You can review a course only after completing it");
        }
        Long rating = ReviewRules.rating(request.rating());
        String comment = ReviewRules.comment(request.comment());

        Review review = reviews.findByEnrollmentId(enrolmentId).orElse(null);
        if (review != null && review.isActive()) {
            throw new DuplicateReviewException();
        }
        if (review == null) {
            review = Review.builder()
                    .enrollmentId(enrolmentId)
                    .courseId(enrolment.courseId())
                    .userId(enrolment.userId())
                    .build();
        }
        // New review, or a soft-deleted one written again (the table allows one row per enrolment)
        review.setRating(rating);
        review.setComment(comment);
        review.setActive(true);
        markPending(review);

        Review saved;
        try {
            saved = reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateReviewException();
        }
        events.publishEvent(submitted(saved, false));
        return toResponse(saved);
    }

    @Transactional
    public ReviewResponse updateReview(ReviewActor actor, Long reviewId, ReviewRequest request) {
        ReviewRules.requireLearner(actor, "edit reviews");
        Review review = findActive(reviewId);
        if (!review.getUserId().equals(actor.userId())) {
            throw new ReviewAccessDeniedException("NOT_REVIEW_OWNER", "You can only change your own review");
        }
        review.setRating(ReviewRules.rating(request.rating()));
        review.setComment(ReviewRules.comment(request.comment()));
        // An edited review must be checked again before it is public
        markPending(review);
        Review saved = reviews.saveAndFlush(review);
        events.publishEvent(submitted(saved, true));
        return toResponse(saved);
    }

    /** Soft delete: the owner or an admin. */
    @Transactional
    public void deleteReview(ReviewActor actor, Long reviewId) {
        Review review = findActive(reviewId);
        boolean owner = actor.isLearner() && review.getUserId().equals(actor.userId());
        if (!owner && !actor.isAdmin()) {
            throw new ReviewAccessDeniedException("NOT_REVIEW_OWNER", "You can only delete your own review");
        }
        review.setActive(false);
        reviews.save(review);
    }

    public List<ReviewResponse> getMyReviews(ReviewActor actor) {
        ReviewRules.requireLearner(actor, "see their own reviews");
        List<Review> mine = reviews.findByUserIdAndActiveTrueOrderByCreatedAtDesc(actor.userId());
        if (mine.isEmpty()) {
            return List.of();
        }
        Map<Long, String> courseNames = courses.findNames(mine.stream().map(Review::getCourseId).distinct().toList());
        Map<Long, String> names = reviewers.displayNames(List.of(actor.userId()));
        return mine.stream()
                .map(r -> ReviewMapper.toResponse(r, courseNames.get(r.getCourseId()), names.get(r.getUserId())))
                .toList();
    }

    /** The learner's COMPLETED enrolments, each marked with its review (if any): drives "Write a review". */
    /**
     * Everything the learner's "Courses you can review" page needs in one call: each enrolment (not cancelled)
     * with course name, trainer name, and whether it can still be reviewed.
     */
    public List<EligibleEnrolmentResponse> getEligibleEnrolments(ReviewActor actor) {
        ReviewRules.requireLearner(actor, "review courses");
        List<EnrollmentGateway.LearnerEnrollment> mine = enrollments.findByUser(actor.userId());
        Map<Long, Review> byEnrolment = reviews.findByUserIdAndActiveTrueOrderByCreatedAtDesc(actor.userId()).stream()
                .collect(Collectors.toMap(Review::getEnrollmentId, Function.identity(), (a, b) -> a));
        Map<Long, String> trainers = reviewers.displayNames(
                mine.stream().map(EnrollmentGateway.LearnerEnrollment::trainerId).distinct().toList());
        return mine.stream()
                .map(e -> {
                    Review r = byEnrolment.get(e.enrollmentId());
                    return new EligibleEnrolmentResponse(e.enrollmentId(), e.courseId(), e.courseName(),
                            trainers.getOrDefault(e.trainerId(), "Trainer"), e.status(), e.completedAt(),
                            e.isCompleted() && r == null,
                            r == null ? null : r.getId(), r == null ? null : r.getStatus());
                })
                .toList();
    }

    /** Approved reviews of a course, sorted newest | highest | lowest, page 0-based, size 1-50. */
    public PageResponse<PublicReviewResponse> getCourseReviews(Long courseId, String sort, int page, int size) {
        ReviewSort order = ReviewSort.from(sort);
        var pageable = ReviewRules.page(page, size, order.sort());
        requireCourse(courseId);
        Page<Review> result = reviews.findByCourseIdAndStatusAndActiveTrue(courseId, ReviewStatus.APPROVED, pageable);
        Map<Long, String> names = reviewers.displayNames(result.getContent().stream().map(Review::getUserId).distinct().toList());
        return PageResponse.from(result.map(r -> ReviewMapper.toPublic(r, names.get(r.getUserId()))));
    }

    public RatingSummaryResponse getRatingSummary(Long courseId) {
        CourseInfo course = requireCourse(courseId);
        return RatingSummaryCalculator.summarize(courseId, course.name(), reviews.countApprovedRatings(List.of(courseId)));
    }

    private CourseInfo requireCourse(Long courseId) {
        return courses.findById(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private Review findActive(Long reviewId) {
        return reviews.findByIdAndActiveTrue(reviewId).orElseThrow(() -> new ReviewNotFoundException(reviewId));
    }

    private static void markPending(Review review) {
        review.setStatus(ReviewStatus.PENDING);
        review.setModeratedBy(null);
        review.setModeratedAt(null);
        review.setRejectionReason(null);
    }

    private ReviewSubmittedEvent submitted(Review review, boolean resubmitted) {
        return new ReviewSubmittedEvent(review.getId(), review.getEnrollmentId(), review.getCourseId(),
                review.getUserId(), review.getRating().intValue(), resubmitted, Instant.now(clock));
    }

    private ReviewResponse toResponse(Review review) {
        String courseName = courses.findNames(List.of(review.getCourseId())).get(review.getCourseId());
        String reviewer = reviewers.displayNames(List.of(review.getUserId())).get(review.getUserId());
        return ReviewMapper.toResponse(review, courseName, reviewer);
    }
}
