package com.revature.lms.content.dto;

import com.revature.lms.content.domain.LessonType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Fields shared by lesson creation and full updates. The module ID comes from the route. */
public record LessonRequest(
        @NotBlank String title,
        String content,
        @NotNull LessonType lessonType,
        @NotNull @Positive Long position,
        @NotNull Boolean required
) {
}
