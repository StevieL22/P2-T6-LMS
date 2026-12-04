package com.revature.lms.content.dto;

import java.time.Instant;

/** Progress for the current learner. A lesson without a progress row has status NOT_STARTED. */
public record LessonProgressResponse(
        Long lessonId,
        Status status,
        Instant startedAt,
        Instant completedAt
) {
    // This response includes NOT_STARTED even though there is no database row for that state.
    public enum Status {
        NOT_STARTED,
        IN_PROGRESS,
        COMPLETED
    }
}
