package com.revature.lms.review.application.service;

import com.revature.lms.review.exception.InvalidReviewRequestException;
import org.springframework.data.domain.Sort;

import java.util.Locale;

/** Sort options of the course review list: ?sort=newest (default) | highest | lowest. */
public enum ReviewSort {
    NEWEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    HIGHEST(Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    LOWEST(Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

    private final Sort sort;

    ReviewSort(Sort sort) {
        this.sort = sort;
    }

    public Sort sort() {
        return sort;
    }

    /** Case-insensitive; null or blank means NEWEST; anything else is 400 INVALID_SORT. */
    public static ReviewSort from(String value) {
        if (value == null || value.isBlank()) {
            return NEWEST;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidReviewRequestException("INVALID_SORT", "sort must be newest, highest or lowest");
        }
    }
}
