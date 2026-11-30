package com.revature.lms.enrolment.dto;

import com.revature.lms.enrolment.domain.EnrolmentStatus;
import java.time.Instant;

/** Returned by POST /courses/{courseId}/enrolments and GET /enrolments/me. */
public record EnrolmentResponse(
        Long id,
        Long courseId,
        String courseTitle,
        EnrolmentStatus status,
        Instant enrolledAt,
        Instant completedAt
) {}
