package com.revature.lms.content.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.revature.lms.content.domain.CourseModule;
import com.revature.lms.content.domain.Lesson;
import com.revature.lms.content.domain.LessonProgress;
import com.revature.lms.content.domain.LessonProgressStatus;
import com.revature.lms.content.dto.CourseProgressResponse;
import com.revature.lms.content.dto.LessonProgressResponse;
import com.revature.lms.content.repository.CourseModuleRepository;
import com.revature.lms.content.repository.LessonProgressRepository;
import com.revature.lms.content.repository.LessonRepository;
import com.revature.lms.content.event.CourseProgressChangedEvent;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProgressService {

    private final ContentPermissions permissions;
    private final CourseModuleRepository modules;
    private final LessonRepository lessons;
    private final LessonProgressRepository progress;
    private final ApplicationEventPublisher events;

    ProgressService(ContentPermissions permissions, CourseModuleRepository modules,
                    LessonRepository lessons, LessonProgressRepository progress, ApplicationEventPublisher events) {
        this.permissions = permissions;
        this.modules = modules;
        this.lessons = lessons;
        this.progress = progress;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public CourseProgressResponse summary(long courseId, Authentication auth) {
        long enrollmentId = permissions.requireEnrollment(courseId, auth);
        Map<Long, LessonProgress> progressByLesson = progress.findByEnrollmentId(enrollmentId).stream()
                .collect(Collectors.toMap(LessonProgress::getLessonId, Function.identity()));
        List<LessonProgressResponse> lessonProgress = new ArrayList<>();
        int required = 0;
        int completed = 0;
        for (CourseModule module : modules.findByCourseIdAndActiveTrueOrderByPositionAsc(courseId)) {
            for (Lesson lesson : lessons.findByModuleIdAndActiveTrueOrderByPositionAsc(module.getId())) {
                LessonProgressResponse item = ContentResponses.progress(lesson.getId(), progressByLesson.get(lesson.getId()));
                lessonProgress.add(item);
                if (lesson.isRequired()) {
                    required++;
                    if (item.status() == LessonProgressResponse.Status.COMPLETED) {
                        completed++;
                    }
                }
            }
        }
        // An empty or optional-only course has no required work to finish.
        return new CourseProgressResponse(courseId, required, completed, required == completed, lessonProgress);
    }

    public LessonProgressResponse update(long courseId, long moduleId, long lessonId,
                                         LessonProgressStatus requestedStatus, Authentication auth) {
        long enrollmentId = permissions.requireEnrollment(courseId, auth);
        modules.findByIdAndCourseId(moduleId, courseId).filter(CourseModule::isActive)
                .orElseThrow(() -> new ContentException(HttpStatus.NOT_FOUND, "Module not found."));
        // Serialize writes for the same lesson so simultaneous first visits cannot create duplicate progress.
        lessons.findForUpdateByIdAndModuleId(lessonId, moduleId).filter(Lesson::isActive)
                .orElseThrow(() -> new ContentException(HttpStatus.NOT_FOUND, "Lesson not found."));
        LessonProgress row = progress.findByEnrollmentIdAndLessonId(enrollmentId, lessonId).orElse(null);
        Instant now = Instant.now();
        if (row == null) {
            Instant completedAt = requestedStatus == LessonProgressStatus.COMPLETED ? now : null;
            row = progress.save(new LessonProgress(enrollmentId, lessonId, requestedStatus, now, completedAt));
        } else if (row.getStatus() == LessonProgressStatus.IN_PROGRESS
                && requestedStatus == LessonProgressStatus.COMPLETED) {
            row.setStatus(LessonProgressStatus.COMPLETED);
            if (row.getStartedAt() == null) {
                row.setStartedAt(now);
            }
            row.setCompletedAt(now.isBefore(row.getStartedAt()) ? row.getStartedAt() : now);
        }
        // Retrying a start or completion keeps the original timestamps and never reverses completion.
        progress.flush();
        events.publishEvent(new CourseProgressChangedEvent(courseId, enrollmentId));
        return ContentResponses.progress(lessonId, row);
    }
}
