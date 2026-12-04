package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.UpdateSettingsRequest;
import com.revature.lms.assessment.application.service.AssessmentService;
import com.revature.lms.assessment.config.AssessmentSecurityConfig;
import com.revature.lms.assessment.security.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Trainer/admin: create, edit, change settings, publish/close/reopen/archive and soft-delete quizzes.
 * Everyone (logged in): list a course's quizzes and view one - learners never get the correct answers.
 * Thin on purpose: read the caller from the token, call the service, choose the HTTP status.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Assessments", description = "Quizzes of a course: create, edit, publish, view")
@SecurityRequirement(name = AssessmentSecurityConfig.BEARER_AUTH)
@ApiResponse(responseCode = "401", description = "No token, or the token is invalid/expired",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Logged in, but not allowed (role or course ownership)",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "404", description = "Course or assessment not found (drafts are hidden from learners)",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class AssessmentController {

    private final AssessmentService assessmentService;
    private final CurrentUserProvider currentUserProvider;

    public AssessmentController(AssessmentService assessmentService, CurrentUserProvider currentUserProvider) {
        this.assessmentService = assessmentService;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping("/courses/{courseId}/assessments")
    @Operation(summary = "Create a DRAFT quiz with its questions (course trainer or admin)")
    @ApiResponse(responseCode = "201", description = "Created; Location header points to the new quiz")
    @ApiResponse(responseCode = "400", description = "Invalid fields, or a question without exactly one correct option",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<AssessmentResponse> create(@PathVariable Long courseId,
                                                     @Valid @RequestBody CreateAssessmentRequest request) {
        AssessmentResponse created = assessmentService.create(courseId, request, currentUserProvider.currentUser());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/assessments/{assessmentId}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/courses/{courseId}/assessments")
    @Operation(summary = "List a course's quizzes (learners: PUBLISHED and CLOSED only, and must be enrolled)")
    public List<AssessmentSummaryResponse> listForCourse(@PathVariable Long courseId) {
        return assessmentService.listForCourse(courseId, currentUserProvider.currentUser());
    }

    @GetMapping("/assessments/{assessmentId}")
    @Operation(summary = "View one quiz (learners never see which option is correct)")
    public AssessmentResponse getById(@PathVariable Long assessmentId) {
        return assessmentService.getById(assessmentId, currentUserProvider.currentUser());
    }

    @PutMapping("/assessments/{assessmentId}")
    @Operation(summary = "Replace a DRAFT quiz's details and questions")
    @ApiResponse(responseCode = "409", description = "Not a DRAFT any more (ASSESSMENT_NOT_EDITABLE)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AssessmentResponse updateDraft(@PathVariable Long assessmentId,
                                          @Valid @RequestBody CreateAssessmentRequest request) {
        return assessmentService.updateDraft(assessmentId, request, currentUserProvider.currentUser());
    }

    @PatchMapping("/assessments/{assessmentId}/settings")
    @Operation(summary = "Change max attempts, time limit and due date (any status except ARCHIVED)")
    public AssessmentResponse updateSettings(@PathVariable Long assessmentId,
                                             @Valid @RequestBody UpdateSettingsRequest request) {
        return assessmentService.updateSettings(assessmentId, request, currentUserProvider.currentUser());
    }

    @PatchMapping("/assessments/{assessmentId}/publish")
    @Operation(summary = "DRAFT -> PUBLISHED (learners can now take it)")
    @ApiResponse(responseCode = "409", description = "Wrong status, no questions, or due date passed",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AssessmentResponse publish(@PathVariable Long assessmentId) {
        return assessmentService.publish(assessmentId, currentUserProvider.currentUser());
    }

    @PatchMapping("/assessments/{assessmentId}/close")
    @Operation(summary = "PUBLISHED -> CLOSED (no new attempts; results stay visible)")
    public AssessmentResponse close(@PathVariable Long assessmentId) {
        return assessmentService.close(assessmentId, currentUserProvider.currentUser());
    }

    @PatchMapping("/assessments/{assessmentId}/reopen")
    @Operation(summary = "CLOSED -> PUBLISHED (blocked if the due date has passed)")
    public AssessmentResponse reopen(@PathVariable Long assessmentId) {
        return assessmentService.reopen(assessmentId, currentUserProvider.currentUser());
    }

    @PatchMapping("/assessments/{assessmentId}/archive")
    @Operation(summary = "PUBLISHED or CLOSED -> ARCHIVED (hidden from learners)")
    public AssessmentResponse archive(@PathVariable Long assessmentId) {
        return assessmentService.archive(assessmentId, currentUserProvider.currentUser());
    }

    @DeleteMapping("/assessments/{assessmentId}")
    @Operation(summary = "Soft delete (is_active = false); attempts are kept")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> delete(@PathVariable Long assessmentId) {
        assessmentService.delete(assessmentId, currentUserProvider.currentUser());
        return ResponseEntity.noContent().build();
    }
}
