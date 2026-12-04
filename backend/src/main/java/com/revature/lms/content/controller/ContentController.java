package com.revature.lms.content.controller;

import com.revature.lms.content.dto.CourseContentResponse;
import com.revature.lms.content.dto.CourseProgressResponse;
import com.revature.lms.content.dto.LessonProgressResponse;
import com.revature.lms.content.dto.LessonRequest;
import com.revature.lms.content.dto.LessonResponse;
import com.revature.lms.content.dto.ModuleRequest;
import com.revature.lms.content.dto.ModuleResponse;
import com.revature.lms.content.dto.ProgressRequest;
import com.revature.lms.content.dto.ReorderRequest;
import com.revature.lms.content.dto.ResourceRequest;
import com.revature.lms.content.dto.ResourceResponse;
import com.revature.lms.content.service.ContentService;
import com.revature.lms.content.service.ProgressService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Maps HTTP requests to services. Spring Security supplies the authenticated identity. */
@RestController
@RequestMapping("/api/v1/courses/{courseId}/content")
@Tag(name = "Learning Content and Delivery")
@SecurityRequirement(name = "bearerAuth")
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class ContentController {

    private final ContentService content;
    private final ProgressService progress;

    public ContentController(ContentService content, ProgressService progress) {
        this.content = content;
        this.progress = progress;
    }

    @GetMapping
    @Operation(summary = "Read course content", description = "Owner trainer, admin, or enrolled learner of a published course.")
    public CourseContentResponse content(@PathVariable @Positive long courseId, Authentication auth) {
        return content.content(courseId, auth);
    }

    @GetMapping("/editor")
    @Operation(summary = "Read the trainer editor, including inactive rows", description = "Owner trainer or admin.")
    public CourseContentResponse editor(@PathVariable @Positive long courseId, Authentication auth) {
        return content.editor(courseId, auth);
    }

    @PostMapping("/modules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a course module", description = "Owner trainer or admin.")
    public ModuleResponse createModule(@PathVariable @Positive long courseId, @Valid @RequestBody ModuleRequest request,
                                       Authentication auth) {
        return content.createModule(courseId, request, auth);
    }

    @PutMapping("/modules/{moduleId}")
    @Operation(summary = "Update a course module", description = "Owner trainer or admin.")
    public ModuleResponse updateModule(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                       @Valid @RequestBody ModuleRequest request, Authentication auth) {
        return content.updateModule(courseId, moduleId, request, auth);
    }

    @DeleteMapping("/modules/{moduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a course module", description = "Owner trainer or admin.")
    public void deactivateModule(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                 Authentication auth) {
        content.deactivateModule(courseId, moduleId, auth);
    }

    @PutMapping("/modules/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reorder active course modules", description = "Owner trainer or admin. Supply every active module ID.")
    public void reorderModules(@PathVariable @Positive long courseId, @Valid @RequestBody ReorderRequest request,
                               Authentication auth) {
        content.reorderModules(courseId, request.orderedIds(), auth);
    }

    @PostMapping("/modules/{moduleId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a lesson", description = "Owner trainer or admin.")
    public LessonResponse createLesson(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                       @Valid @RequestBody LessonRequest request, Authentication auth) {
        return content.createLesson(courseId, moduleId, request, auth);
    }

    @PutMapping("/modules/{moduleId}/lessons/{lessonId}")
    @Operation(summary = "Update a lesson", description = "Owner trainer or admin.")
    public LessonResponse updateLesson(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                       @PathVariable @Positive long lessonId, @Valid @RequestBody LessonRequest request,
                                       Authentication auth) {
        return content.updateLesson(courseId, moduleId, lessonId, request, auth);
    }

    @DeleteMapping("/modules/{moduleId}/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a lesson", description = "Owner trainer or admin.")
    public void deactivateLesson(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                 @PathVariable @Positive long lessonId, Authentication auth) {
        content.deactivateLesson(courseId, moduleId, lessonId, auth);
    }

    @PutMapping("/modules/{moduleId}/lessons/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reorder active lessons", description = "Owner trainer or admin. Supply every active lesson ID.")
    public void reorderLessons(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                               @Valid @RequestBody ReorderRequest request, Authentication auth) {
        content.reorderLessons(courseId, moduleId, request.orderedIds(), auth);
    }

    @PostMapping("/modules/{moduleId}/lessons/{lessonId}/resources")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add supplementary resource metadata", description = "Owner trainer or admin.")
    public ResourceResponse createResource(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                           @PathVariable @Positive long lessonId, @Valid @RequestBody ResourceRequest request,
                                           Authentication auth) {
        return content.createResource(courseId, moduleId, lessonId, request, auth);
    }

    @PutMapping("/modules/{moduleId}/lessons/{lessonId}/resources/{resourceId}")
    @Operation(summary = "Update supplementary resource metadata", description = "Owner trainer or admin.")
    public ResourceResponse updateResource(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                           @PathVariable @Positive long lessonId, @PathVariable @Positive long resourceId,
                                           @Valid @RequestBody ResourceRequest request, Authentication auth) {
        return content.updateResource(courseId, moduleId, lessonId, resourceId, request, auth);
    }

    @GetMapping("/progress")
    @Operation(summary = "Read my course progress", description = "Enrolled learner of a published course.")
    public CourseProgressResponse summary(@PathVariable @Positive long courseId, Authentication auth) {
        return progress.summary(courseId, auth);
    }

    @PutMapping("/modules/{moduleId}/lessons/{lessonId}/progress")
    @Operation(summary = "Start or complete my lesson", description = "Enrolled learner. Repeating a request preserves timestamps.")
    public LessonProgressResponse updateProgress(@PathVariable @Positive long courseId, @PathVariable @Positive long moduleId,
                                                 @PathVariable @Positive long lessonId, @Valid @RequestBody ProgressRequest request,
                                                 Authentication auth) {
        return progress.update(courseId, moduleId, lessonId, request.status(), auth);
    }
}
