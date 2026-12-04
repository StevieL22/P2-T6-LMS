package com.revature.lms.assessment.domain.enums;

/**
 * Status of an attempt. Attempts have two phases so the server can enforce time limits:
 * the learner STARTS (IN_PROGRESS, start time and deadline recorded), then SUBMITS.
 */
public enum AttemptStatus {
    /** Started, not submitted yet. At most one per learner per quiz (database index). */
    IN_PROGRESS,
    /** Submitted in time and graded. */
    SUBMITTED,
    /** The deadline passed before a valid submission. Counts as a used attempt. */
    EXPIRED
}
