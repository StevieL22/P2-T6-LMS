package com.revature.lms.review.trainerfeedback.application.dto;

import java.time.OffsetDateTime;

/** Trainer: one of my courses and its open feedback request (if any). No learner data. */
public record TrainerFeedbackCourseResponse(
        Long courseId,
        String courseName,
        Long openRequestId,
        OffsetDateTime openRequestClosesAt) {
}
