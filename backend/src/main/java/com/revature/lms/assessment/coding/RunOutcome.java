package com.revature.lms.assessment.coding;

/** How one run of the learner's program ended. Only OK can pass a test. */
public enum RunOutcome {
    /** Exited normally (exit code 0). */
    OK,
    /** Ran longer than the time limit and was killed. */
    TIMEOUT,
    /** Ended with an exception / non-zero exit code. */
    RUNTIME_ERROR,
    /** Printed more than the output limit and was killed. */
    OUTPUT_LIMIT
}
