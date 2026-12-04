package com.revature.lms.content.dto;

import java.util.List;

/** Ordered curriculum returned after the service checks course access. */
public record CourseContentResponse(Long courseId, List<ModuleResponse> modules) {
}
