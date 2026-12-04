package com.revature.lms.content.dto;

import java.util.List;

import com.revature.lms.content.domain.LessonType;

/** Lesson details and its resources in position order. */
public record LessonResponse(
        Long id,
        Long moduleId,
        String title,
        String content,
        LessonType lessonType,
        Long position,
        boolean required,
        boolean active,
        List<ResourceResponse> resources
) {
}
