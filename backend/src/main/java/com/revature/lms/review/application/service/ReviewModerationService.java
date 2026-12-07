package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.ModerationStatsResponse;
import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.RejectReviewRequest;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.mapper.ReviewMapper;
import com.revature.lms.review.config.ReviewConfig;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.event.ReviewModeratedEvent;
import com.revature.lms.review.exception.InvalidModerationException;
import com.revature.lms.review.exception.InvalidReviewRequestException;
import com.revature.lms.review.exception.ReviewNotFoundException;
import com.revature.lms.review.repository.ReviewRepository;
import com.revature.lms.review.repository.ReviewRepository.StatusCount;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin moderation (FR-M5-08..10): queue filtered by status (default PENDING, "ALL" for every status),
 * stat cards, approve, reject with a reason. Approve works on PENDING or REJECTED reviews, reject on
 * PENDING or APPROVED ones (an approved review can be taken down); repeating a decision is 409.
 */
@Service
@Transactional(readOnly = true)
public class ReviewModerationService {

    private static final Sort QUEUE_ORDER = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));

    private final ReviewRepository reviews;
    private final CourseGateway courses;
    private final ReviewerDirectory reviewers;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReviewModerationService(ReviewRepository reviews, CourseGateway courses, ReviewerDirectory reviewers,
                                   ApplicationEventPublisher events, @Qualifier(ReviewConfig.CLOCK) Clock clock) {
        this.reviews = reviews;
        this.courses = courses;
        this.reviewers = reviewers;
        this.events = events;
        this.clock = clock;
    }

    public PageResponse<ReviewResponse> getQueue(ReviewActor actor, String status, int page, int size) {
        ReviewRules.requireAdmin(actor);
        ReviewStatus filter = parseStatus(status);
        var pageable = ReviewRules.page(page, size, QUEUE_ORDER);
        Page<Review> result = filter == null
                ? reviews.findByActiveTrue(pageable)
                : reviews.findByStatusAndActiveTrue(filter, pageable);
        List<Review> content = result.getContent();
        Map<Long, String> courseNames = courses.findNames(content.stream().map(Review::getCourseId).distinct().toList());
        Map<Long, String> names = reviewers.displayNames(content.stream().map(Review::getUserId).distinct().toList());
        return PageResponse.from(result.map(r ->
                ReviewMapper.toResponse(r, courseNames.get(r.getCourseId()), names.get(r.getUserId()))));
    }

    public ModerationStatsResponse getStats(ReviewActor actor) {
        ReviewRules.requireAdmin(actor);
        Map<ReviewStatus, Long> counts = new EnumMap<>(ReviewStatus.class);
        for (StatusCount row : reviews.countActiveByStatus()) {
            counts.put(row.getStatus(), row.getTotal());
        }
        long pending = counts.getOrDefault(ReviewStatus.PENDING, 0L);
        long approved = counts.getOrDefault(ReviewStatus.APPROVED, 0L);
        long rejected = counts.getOrDefault(ReviewStatus.REJECTED, 0L);
        return new ModerationStatsResponse(pending, approved, rejected, pending + approved + rejected);
    }

    @Transactional
    public ReviewResponse approve(ReviewActor actor, Long reviewId) {
        ReviewRules.requireAdmin(actor);
        Review review = findActive(reviewId);
        if (review.getStatus() == ReviewStatus.APPROVED) {
            throw new InvalidModerationException("Review " + reviewId + " is already approved");
        }
        return decide(actor, review, ReviewStatus.APPROVED, null);
    }

    @Transactional
    public ReviewResponse reject(ReviewActor actor, Long reviewId, RejectReviewRequest request) {
        ReviewRules.requireAdmin(actor);
        String reason = ReviewRules.reason(request.reason());
        Review review = findActive(reviewId);
        if (review.getStatus() == ReviewStatus.REJECTED) {
            throw new InvalidModerationException("Review " + reviewId + " is already rejected");
        }
        return decide(actor, review, ReviewStatus.REJECTED, reason);
    }

    private ReviewResponse decide(ReviewActor actor, Review review, ReviewStatus decision, String reason) {
        Instant now = Instant.now(clock);
        review.setStatus(decision);
        review.setRejectionReason(reason);
        review.setModeratedBy(actor.userId());
        review.setModeratedAt(OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
        Review saved = reviews.saveAndFlush(review);

        String courseName = courses.findNames(List.of(saved.getCourseId())).get(saved.getCourseId());
        String reviewer = reviewers.displayNames(List.of(saved.getUserId())).get(saved.getUserId());
        events.publishEvent(new ReviewModeratedEvent(saved.getId(), saved.getEnrollmentId(), saved.getCourseId(),
                courseName, saved.getUserId(), decision, reason, actor.userId(), now));
        return ReviewMapper.toResponse(saved, courseName, reviewer);
    }

    private Review findActive(Long reviewId) {
        return reviews.findByIdAndActiveTrue(reviewId).orElseThrow(() -> new ReviewNotFoundException(reviewId));
    }

    /** null/blank = PENDING, "ALL" = every status (returns null), otherwise a ReviewStatus or 400 INVALID_STATUS. */
    private static ReviewStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return ReviewStatus.PENDING;
        }
        String value = status.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(value)) {
            return null;
        }
        try {
            return ReviewStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new InvalidReviewRequestException("INVALID_STATUS", "status must be PENDING, APPROVED, REJECTED or ALL");
        }
    }
}
