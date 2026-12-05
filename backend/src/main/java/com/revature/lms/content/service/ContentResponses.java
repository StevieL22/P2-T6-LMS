package com.revature.lms.content.service;

import java.util.List;

import com.revature.lms.content.domain.CourseModule;
import com.revature.lms.content.domain.Lesson;
import com.revature.lms.content.domain.LessonProgress;
import com.revature.lms.content.domain.LessonResource;
import com.revature.lms.content.dto.LessonProgressResponse;
import com.revature.lms.content.dto.LessonResponse;
import com.revature.lms.content.dto.ModuleResponse;
import com.revature.lms.content.dto.ResourceResponse;

/** Converts persistence objects to the shapes returned by the API. */
final class ContentResponses {

    private ContentResponses() {
    }

    static ModuleResponse module(CourseModule module, List<LessonResponse> lessons) {
        return new ModuleResponse(module.getId(), module.getCourseId(), module.getTitle(), module.getDescription(),
                module.getPosition(), module.isActive(), lessons);
    }

    static LessonResponse lesson(Lesson lesson, List<ResourceResponse> resources) {
        return new LessonResponse(lesson.getId(), lesson.getModuleId(), lesson.getTitle(), lesson.getContent(),
                lesson.getLessonType(), lesson.getPosition(), lesson.isRequired(), lesson.isActive(), resources);
    }

    static ResourceResponse resource(LessonResource resource) {
        return new ResourceResponse(resource.getId(), resource.getLessonId(), resource.getTitle(),
                resource.getResourceType(), resource.getResourceUrl(), resource.getPosition());
    }

    static LessonProgressResponse progress(long lessonId, LessonProgress row) {
        if (row == null) {
            return new LessonProgressResponse(lessonId, LessonProgressResponse.Status.NOT_STARTED, null, null);
        }
        return new LessonProgressResponse(lessonId, LessonProgressResponse.Status.valueOf(row.getStatus().name()),
                row.getStartedAt(), row.getCompletedAt());
    }
}
