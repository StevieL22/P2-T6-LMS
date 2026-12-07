package com.revature.lms.review.application.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What the review module needs to know about a course (table monolith.course, owned by M2).
 * Today's implementation is JdbcReviewCourseGateway (read-only SQL). When M2's course service is on
 * develop, write an adapter that calls it - this interface stays the same.
 */
public interface CourseGateway {

    Optional<CourseInfo> findById(Long courseId);

    /** Active courses taught by one trainer, ordered by name. */
    List<CourseInfo> findActiveByTrainer(Long trainerId);

    /** Every active course, ordered by name (admin view). */
    List<CourseInfo> findAllActive();

    /** Course names by id; unknown ids are simply missing from the map. */
    Map<Long, String> findNames(Collection<Long> courseIds);

    record CourseInfo(Long courseId, Long trainerId, String name, boolean active) {
    }
}
