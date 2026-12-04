package com.revature.lms.assessment.domain.enums;

/**
 * Lifecycle of a quiz. Only moves forward: DRAFT -> PUBLISHED -> ARCHIVED.
 */
public enum AssessmentStatus {
    /** Trainer is still building it; learners cannot see it. Questions can be changed. */
    DRAFT,
    /** Visible to enrolled learners; attempts can be submitted. Questions are locked. */
    PUBLISHED,
    /** Closed: no new attempts, but old attempts and results are kept. */
    ARCHIVED
}
