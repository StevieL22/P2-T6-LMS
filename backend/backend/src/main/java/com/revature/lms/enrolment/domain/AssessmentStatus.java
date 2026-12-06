package com.revature.lms.enrolment.domain;

/** Lifecycle of an assessment. Learners only see PUBLISHED assessments. */
public enum AssessmentStatus {
    /** Trainer is still editing; hidden from learners. */
    DRAFT,
    /** Visible to enrolled learners; attempts can be submitted. */
    PUBLISHED,
    /** No new attempts; existing attempts and results are kept. */
    ARCHIVED
}
