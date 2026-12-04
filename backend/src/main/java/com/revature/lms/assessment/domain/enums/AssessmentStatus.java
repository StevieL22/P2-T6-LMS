package com.revature.lms.assessment.domain.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a quiz:
 * DRAFT -publish-> PUBLISHED -close-> CLOSED -reopen-> PUBLISHED; PUBLISHED or CLOSED -archive-> ARCHIVED.
 * (Soft delete is separate: the is_active flag, allowed in any status.)
 */
public enum AssessmentStatus {
    /** Trainer is still building it; learners cannot see it. The only status where questions can change. */
    DRAFT,
    /** Visible to enrolled learners; attempts can be started (unless the due date has passed). */
    PUBLISHED,
    /** Still visible to learners so they can see their results, but no new attempts. Can be reopened. */
    CLOSED,
    /** Put away: hidden from learners, no attempts. Old attempts and results are kept. */
    ARCHIVED;

    /** The statuses a learner may see. */
    public static final Set<AssessmentStatus> VISIBLE_TO_LEARNERS =
            Collections.unmodifiableSet(EnumSet.of(PUBLISHED, CLOSED));
}
