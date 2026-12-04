package com.revature.lms.content.dto;

import java.util.List;

/** Content completion counts required lessons. Overall enrollment completion belongs to M4. */
public record CourseProgressResponse(
        Long courseId,
        int requiredLessonCount,
        int completedRequiredLessonCount,
        boolean contentComplete,
        List<LessonProgressResponse> lessons
) {
}
