package com.revature.lms.review;

import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.review.application.dto.ReviewRequest;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.application.service.EnrollmentGateway.EnrollmentInfo;
import com.revature.lms.review.application.service.ReviewActor;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Test data shared by the review unit tests. Mirrors foreign-tables.sql ids. */
public final class ReviewFixtures {

    public static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    public static final long ADMIN_ID = 1L;
    public static final long TRAINER_ID = 5L;
    public static final long OTHER_TRAINER_ID = 6L;
    public static final long LEARNER_ID = 7L;
    public static final long OTHER_LEARNER_ID = 8L;

    public static final long COURSE_ID = 1L;
    public static final long ENROLLMENT_ID = 11L;
    public static final long REVIEW_ID = 100L;

    public static final ReviewActor ADMIN = new ReviewActor(ADMIN_ID, RoleName.ADMIN);
    public static final ReviewActor TRAINER = new ReviewActor(TRAINER_ID, RoleName.TRAINER);
    public static final ReviewActor OTHER_TRAINER = new ReviewActor(OTHER_TRAINER_ID, RoleName.TRAINER);
    public static final ReviewActor LEARNER = new ReviewActor(LEARNER_ID, RoleName.LEARNER);
    public static final ReviewActor OTHER_LEARNER = new ReviewActor(OTHER_LEARNER_ID, RoleName.LEARNER);

    public static final CourseInfo COURSE = new CourseInfo(COURSE_ID, TRAINER_ID, "Java Fundamentals", true);

    public static EnrollmentInfo completedEnrollment() {
        return new EnrollmentInfo(ENROLLMENT_ID, LEARNER_ID, COURSE_ID, "COMPLETED",
                OffsetDateTime.parse("2026-11-20T10:00:00Z"));
    }

    public static EnrollmentInfo activeEnrollment() {
        return new EnrollmentInfo(ENROLLMENT_ID, LEARNER_ID, COURSE_ID, "ACTIVE", null);
    }

    public static ReviewRequest request(int rating, String comment) {
        return new ReviewRequest(rating, comment);
    }

    public static ReviewRequest goodRequest() {
        return request(5, "Clear explanations and great labs.");
    }

    public static Review review(ReviewStatus status) {
        return Review.builder()
                .id(REVIEW_ID)
                .enrollmentId(ENROLLMENT_ID)
                .courseId(COURSE_ID)
                .userId(LEARNER_ID)
                .rating(4L)
                .comment("Solid course with useful exercises.")
                .status(status)
                .active(true)
                .createdAt(OffsetDateTime.parse("2026-11-21T09:00:00Z"))
                .updatedAt(OffsetDateTime.parse("2026-11-21T09:00:00Z"))
                .build();
    }

    private ReviewFixtures() {
    }
}
