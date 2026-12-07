package com.revature.lms.review.application.service;

import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.exception.InvalidRatingException;
import com.revature.lms.review.exception.InvalidReviewRequestException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/**
 * Rules shared by the review services. They repeat the DTO validation on purpose, so the rules hold
 * even when a service is called without the controller (tests, other modules).
 */
public final class ReviewRules {

    public static final int MIN_COMMENT = 10;
    public static final int MIN_REASON = 5;
    public static final int MAX_PAGE_SIZE = 50;

    public static Long rating(Integer rating) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new InvalidRatingException();
        }
        return rating.longValue();
    }

    /** Trimmed comment of 10-1000 characters. */
    public static String comment(String comment) {
        String trimmed = comment == null ? "" : comment.trim();
        if (trimmed.length() < MIN_COMMENT || trimmed.length() > Review.MAX_COMMENT_LENGTH) {
            throw new InvalidReviewRequestException("INVALID_COMMENT",
                    "comment must be between " + MIN_COMMENT + " and " + Review.MAX_COMMENT_LENGTH + " characters");
        }
        return trimmed;
    }

    /** Trimmed rejection reason of 5-500 characters. */
    public static String reason(String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.length() < MIN_REASON || trimmed.length() > Review.MAX_REASON_LENGTH) {
            throw new InvalidReviewRequestException("INVALID_REASON",
                    "reason must be between " + MIN_REASON + " and " + Review.MAX_REASON_LENGTH + " characters");
        }
        return trimmed;
    }

    /** page >= 0 and size 1-50, else 400 INVALID_PAGE. */
    public static PageRequest page(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidReviewRequestException("INVALID_PAGE",
                    "page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page, size, sort);
    }

    public static void requireLearner(ReviewActor actor, String action) {
        if (!actor.isLearner()) {
            throw new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only learners can " + action);
        }
    }

    public static void requireAdmin(ReviewActor actor) {
        if (!actor.isAdmin()) {
            throw new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only admins can moderate reviews");
        }
    }

    private ReviewRules() {
    }
}
