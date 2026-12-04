package com.revature.lms.assessment.coding;

/** What one run printed on stdout, and how it ended. */
public record CaseOutput(RunOutcome outcome, String stdout) {
}
