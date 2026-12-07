package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.repository.ReviewRepository.RatingCount;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds a course's rating summary from (course, stars, count) rows.
 * average = sum(stars * count) / total, rounded HALF_UP to one decimal (14/3 = 4.666.. -> 4.7);
 * 0.0 when there are no approved reviews. ratingCounts always has keys 5,4,3,2,1 in that order.
 */
public final class RatingSummaryCalculator {

    public static RatingSummaryResponse summarize(Long courseId, String courseName, List<RatingCount> rows) {
        Map<Integer, Long> counts = new LinkedHashMap<>();
        for (int stars = 5; stars >= 1; stars--) {
            counts.put(stars, 0L);
        }
        long total = 0;
        long sum = 0;
        for (RatingCount row : rows) {
            if (!Objects.equals(row.getCourseId(), courseId)) {
                continue;
            }
            int stars = row.getRating().intValue();
            long count = row.getTotal();
            counts.merge(stars, count, Long::sum);
            total += count;
            sum += stars * count;
        }
        double average = total == 0 ? 0.0
                : BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP).doubleValue();
        return new RatingSummaryResponse(courseId, courseName, average, total, counts);
    }

    private RatingSummaryCalculator() {
    }
}
