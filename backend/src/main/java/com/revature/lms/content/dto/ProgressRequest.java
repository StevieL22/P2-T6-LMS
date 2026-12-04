package com.revature.lms.content.dto;

import com.revature.lms.content.domain.LessonProgressStatus;
import jakarta.validation.constraints.NotNull;

/** The server uses the learner's enrollment and assigns timestamps. */
public record ProgressRequest(@NotNull LessonProgressStatus status) {
}
