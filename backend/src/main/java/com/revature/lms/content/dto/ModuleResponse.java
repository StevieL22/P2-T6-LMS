package com.revature.lms.content.dto;

import java.util.List;

/** Module details and its lessons in position order. */
public record ModuleResponse(
        Long id,
        Long courseId,
        String title,
        String description,
        Long position,
        boolean active,
        List<LessonResponse> lessons
) {
}
