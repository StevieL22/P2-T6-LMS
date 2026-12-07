package com.revature.lms.assessment.event;

public record AttemptGradedEvent(
        Long learnerId,
        Long courseId,
        String courseTitle,
        double scorePercent,
        boolean passed,
        int attemptsLeft
) {
}
