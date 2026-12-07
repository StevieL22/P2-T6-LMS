package com.revature.lms.content.service;

import java.net.URI;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

import com.revature.lms.content.domain.CourseModule;
import com.revature.lms.content.domain.Lesson;
import com.revature.lms.content.domain.LessonResource;
import com.revature.lms.content.domain.LessonType;
import com.revature.lms.content.dto.CourseContentResponse;
import com.revature.lms.content.dto.LessonRequest;
import com.revature.lms.content.dto.LessonResponse;
import com.revature.lms.content.dto.ModuleRequest;
import com.revature.lms.content.dto.ModuleResponse;
import com.revature.lms.content.dto.ResourceRequest;
import com.revature.lms.content.dto.ResourceResponse;
import com.revature.lms.content.event.CourseCurriculumChangedEvent;
import com.revature.lms.content.repository.CourseModuleRepository;
import com.revature.lms.content.repository.LessonRepository;
import com.revature.lms.content.repository.LessonResourceRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ContentService {

    private final CourseModuleRepository modules;
    private final LessonRepository lessons;
    private final LessonResourceRepository resources;
    private final ContentPermissions permissions;
    private final ApplicationEventPublisher events;

    ContentService(CourseModuleRepository modules, LessonRepository lessons,
                   LessonResourceRepository resources, ContentPermissions permissions,
                   ApplicationEventPublisher events) {
        this.modules = modules;
        this.lessons = lessons;
        this.resources = resources;
        this.permissions = permissions;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public CourseContentResponse content(long courseId, Authentication auth) {
        return curriculum(courseId, permissions.editorView(courseId, auth));
    }

    @Transactional(readOnly = true)
    public CourseContentResponse editor(long courseId, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        return curriculum(courseId, true);
    }

    private CourseContentResponse curriculum(long courseId, boolean editor) {
        List<CourseModule> visibleModules = editor ? modules.findByCourseIdOrderByPositionAsc(courseId)
                : modules.findByCourseIdAndActiveTrueOrderByPositionAsc(courseId);
        return new CourseContentResponse(courseId, visibleModules.stream().map(module -> {
            List<Lesson> visibleLessons = editor ? lessons.findByModuleIdOrderByPositionAsc(module.getId())
                    : lessons.findByModuleIdAndActiveTrueOrderByPositionAsc(module.getId());
            return ContentResponses.module(module, visibleLessons.stream().map(this::lessonResponse).toList());
        }).toList());
    }

    public ModuleResponse createModule(long courseId, ModuleRequest request, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        CourseModule module = modules.saveAndFlush(
                new CourseModule(courseId, request.title().strip(), request.description(), request.position()));
        return ContentResponses.module(module, List.of());
    }

    public ModuleResponse updateModule(long courseId, long moduleId, ModuleRequest request, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        CourseModule module = moduleForUpdate(courseId, moduleId);
        requireActive(module.isActive());
        module.setTitle(request.title().strip());
        module.setDescription(request.description());
        module.setPosition(request.position());
        modules.flush();
        return ContentResponses.module(module, lessons.findByModuleIdOrderByPositionAsc(moduleId).stream()
                .map(this::lessonResponse).toList());
    }

    public void deactivateModule(long courseId, long moduleId, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        moduleForUpdate(courseId, moduleId).setActive(false);
        modules.flush();
        events.publishEvent(new CourseCurriculumChangedEvent(courseId));
    }

    public void reorderModules(long courseId, List<Long> orderedIds, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        // Lock in consistent ID order, then sort the locked rows by their current positions.
        List<CourseModule> all = modules.findForUpdateByCourseIdOrderByIdAsc(courseId).stream()
                .sorted(Comparator.comparing(CourseModule::getPosition)).toList();
        List<CourseModule> active = all.stream().filter(CourseModule::isActive).toList();
        reorder(orderedIds, all.stream().map(CourseModule::getPosition).toList(), active,
                CourseModule::getId, CourseModule::getPosition, CourseModule::setPosition, modules::flush);
    }

    public LessonResponse createLesson(long courseId, long moduleId, LessonRequest request, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        requireActive(module(courseId, moduleId).isActive());
        validateLessonContent(request);
        Lesson lesson = lessons.saveAndFlush(new Lesson(moduleId, request.title().strip(), request.content(),
                request.lessonType(), request.position(), request.required()));
        events.publishEvent(new CourseCurriculumChangedEvent(courseId));
        return ContentResponses.lesson(lesson, List.of());
    }

    public LessonResponse updateLesson(long courseId, long moduleId, long lessonId, LessonRequest request,
                                       Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        requireActive(module(courseId, moduleId).isActive());
        Lesson lesson = lessonForUpdate(moduleId, lessonId);
        requireActive(lesson.isActive());
        validateLessonContent(request);
        lesson.setTitle(request.title().strip());
        lesson.setContent(request.content());
        lesson.setLessonType(request.lessonType());
        lesson.setPosition(request.position());
        lesson.setRequired(request.required());
        lessons.flush();
        events.publishEvent(new CourseCurriculumChangedEvent(courseId));
        return lessonResponse(lesson);
    }

    public void deactivateLesson(long courseId, long moduleId, long lessonId, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        module(courseId, moduleId);
        lessonForUpdate(moduleId, lessonId).setActive(false);
        lessons.flush();
        events.publishEvent(new CourseCurriculumChangedEvent(courseId));
    }

    public void reorderLessons(long courseId, long moduleId, List<Long> orderedIds, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        requireActive(module(courseId, moduleId).isActive());
        List<Lesson> all = lessons.findForUpdateByModuleIdOrderByIdAsc(moduleId).stream()
                .sorted(Comparator.comparing(Lesson::getPosition)).toList();
        List<Lesson> active = all.stream().filter(Lesson::isActive).toList();
        reorder(orderedIds, all.stream().map(Lesson::getPosition).toList(), active,
                Lesson::getId, Lesson::getPosition, Lesson::setPosition, lessons::flush);
    }

    public ResourceResponse createResource(long courseId, long moduleId, long lessonId, ResourceRequest request,
                                           Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        requireActiveLesson(courseId, moduleId, lessonId);
        requireWebUrl(request.resourceUrl());
        return ContentResponses.resource(resources.saveAndFlush(new LessonResource(lessonId, request.title().strip(),
                request.resourceType(), request.resourceUrl().strip(), request.position())));
    }

    public ResourceResponse updateResource(long courseId, long moduleId, long lessonId, long resourceId,
                                           ResourceRequest request, Authentication auth) {
        permissions.requireTrainer(courseId, auth);
        requireActiveLesson(courseId, moduleId, lessonId);
        LessonResource resource = resources.findByIdAndLessonId(resourceId, lessonId)
                .orElseThrow(() -> notFound("Resource"));
        requireWebUrl(request.resourceUrl());
        resource.setTitle(request.title().strip());
        resource.setResourceType(request.resourceType());
        resource.setResourceUrl(request.resourceUrl().strip());
        resource.setPosition(request.position());
        resources.flush();
        return ContentResponses.resource(resource);
    }

    private void requireActiveLesson(long courseId, long moduleId, long lessonId) {
        requireActive(module(courseId, moduleId).isActive());
        requireActive(lesson(moduleId, lessonId).isActive());
    }

    private CourseModule module(long courseId, long moduleId) {
        return modules.findByIdAndCourseId(moduleId, courseId).orElseThrow(() -> notFound("Module"));
    }

    private CourseModule moduleForUpdate(long courseId, long moduleId) {
        return modules.findForUpdateByIdAndCourseId(moduleId, courseId).orElseThrow(() -> notFound("Module"));
    }

    private Lesson lessonForUpdate(long moduleId, long lessonId) {
        return lessons.findForUpdateByIdAndModuleId(lessonId, moduleId).orElseThrow(() -> notFound("Lesson"));
    }

    private Lesson lesson(long moduleId, long lessonId) {
        return lessons.findByIdAndModuleId(lessonId, moduleId).orElseThrow(() -> notFound("Lesson"));
    }

    private LessonResponse lessonResponse(Lesson lesson) {
        return ContentResponses.lesson(lesson, resources.findByLessonIdOrderByPositionAsc(lesson.getId()).stream()
                .map(ContentResponses::resource).toList());
    }

    private void validateLessonContent(LessonRequest request) {
        if (request.lessonType() != LessonType.TEXT) {
            requireWebUrl(request.content());
        }
    }

    private void requireWebUrl(String value) {
        if (value != null) {
            try {
                URI uri = URI.create(value.strip());
                if (uri.getHost() != null && uri.getUserInfo() == null
                        && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
                    return;
                }
            } catch (IllegalArgumentException ignored) {
                // Report malformed and unsupported URLs with the same client-facing message.
            }
        }
        throw new ContentException(HttpStatus.BAD_REQUEST, "Enter an absolute HTTP or HTTPS URL.");
    }

    private void requireActive(boolean active) {
        if (!active) {
            throw new ContentException(HttpStatus.CONFLICT, "This content is inactive.");
        }
    }

    private ContentException notFound(String name) {
        return new ContentException(HttpStatus.NOT_FOUND, name + " not found.");
    }

    /**
     * Keep the existing active positions, including gaps left by inactive rows.
     * Moving through unused positions lets either database enforce uniqueness at every flush.
     */
    private <T> void reorder(List<Long> orderedIds, List<Long> occupied, List<T> active,
                             Function<T, Long> id, Function<T, Long> position,
                             BiConsumer<T, Long> setPosition, Runnable flush) {
        Map<Long, T> remaining = new HashMap<>();
        active.forEach(item -> remaining.put(id.apply(item), item));
        if (orderedIds.size() != active.size()) {
            throw new ContentException(HttpStatus.BAD_REQUEST, "Include each active sibling exactly once.");
        }
        List<T> sorted = orderedIds.stream().map(itemId -> {
            T item = remaining.remove(itemId);
            if (item == null) {
                throw new ContentException(HttpStatus.BAD_REQUEST, "Include each active sibling exactly once.");
            }
            return item;
        }).toList();
        if (active.equals(sorted)) {
            return;
        }

        List<Long> originalSlots = active.stream().map(position).toList();
        long temporaryPosition = occupied.getLast();
        if (temporaryPosition > Long.MAX_VALUE - active.size()) {
            throw new ContentException(HttpStatus.CONFLICT, "These positions are too large to reorder.");
        }
        for (T item : active) {
            setPosition.accept(item, ++temporaryPosition);
        }
        flush.run();
        for (int index = 0; index < sorted.size(); index++) {
            setPosition.accept(sorted.get(index), originalSlots.get(index));
        }
        flush.run();
    }
}
