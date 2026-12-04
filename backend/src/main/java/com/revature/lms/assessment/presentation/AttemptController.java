package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.application.dto.AttemptResultResponse;
import com.revature.lms.assessment.application.dto.AttemptStartResponse;
import com.revature.lms.assessment.application.dto.PageResponse;
import com.revature.lms.assessment.application.dto.RunCodeRequest;
import com.revature.lms.assessment.application.dto.RunSamplesResponse;
import com.revature.lms.assessment.application.dto.SubmitAttemptRequest;
import com.revature.lms.assessment.application.service.AttemptService;
import com.revature.lms.assessment.config.AssessmentSecurityConfig;
import com.revature.lms.assessment.security.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Taking quizzes (learners): start or resume an attempt, submit it, see my history.
 * Reviewing (course trainer / admin): one attempt, or all attempts of a quiz page by page.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Attempts", description = "Take a quiz, submit answers, see results")
@SecurityRequirement(name = AssessmentSecurityConfig.BEARER_AUTH)
@ApiResponse(responseCode = "401", description = "No token, or the token is invalid/expired",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Logged in, but not allowed (role, enrolment or ownership)",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "404", description = "Assessment or attempt not found",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class AttemptController {

    private final AttemptService attemptService;
    private final CurrentUserProvider currentUserProvider;

    public AttemptController(AttemptService attemptService, CurrentUserProvider currentUserProvider) {
        this.attemptService = attemptService;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping("/assessments/{assessmentId}/attempts")
    @Operation(summary = "Start an attempt, or resume my open one (learners). The server sets the deadline.")
    @ApiResponse(responseCode = "201", description = "New attempt started; Location points to it")
    @ApiResponse(responseCode = "200", description = "My open attempt was resumed (no attempt used)")
    @ApiResponse(responseCode = "409", description = "Quiz closed or past due, or no attempts left",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<AttemptStartResponse> start(@PathVariable Long assessmentId) {
        AttemptStartResponse started = attemptService.start(assessmentId, currentUserProvider.currentUser());
        if (started.resumed()) {
            return ResponseEntity.ok(started);
        }
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/attempts/{attemptId}").buildAndExpand(started.attemptId()).toUri();
        return ResponseEntity.created(location).body(started);
    }

    @PostMapping("/attempts/{attemptId}/submit")
    @Operation(summary = "Submit my answers; returns score and pass/fail (never the correct options)")
    @ApiResponse(responseCode = "400", description = "An answer does not belong to this quiz",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Already submitted, or the time limit passed (attempt EXPIRED)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AttemptResultResponse submit(@PathVariable Long attemptId, @Valid @RequestBody SubmitAttemptRequest request) {
        return attemptService.submit(attemptId, request, currentUserProvider.currentUser());
    }

    @PostMapping("/attempts/{attemptId}/questions/{questionId}/run")
    @Operation(summary = "Run my code against the SAMPLE tests of a CODING question (before submitting; nothing is saved)")
    @ApiResponse(responseCode = "400", description = "Not a coding question of this quiz, or the code is empty / too long",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Attempt already submitted, or the time limit passed",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "Running code is disabled on this server, or the runner is busy",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public RunSamplesResponse runSamples(@PathVariable Long attemptId, @PathVariable Long questionId,
                                         @Valid @RequestBody RunCodeRequest request) {
        return attemptService.runSamples(attemptId, questionId, request, currentUserProvider.currentUser());
    }

    @GetMapping("/assessments/{assessmentId}/attempts/me")
    @Operation(summary = "My attempts at this quiz, attempt 1 first (learners)")
    public List<AttemptResultResponse> myAttempts(@PathVariable Long assessmentId) {
        return attemptService.myAttempts(assessmentId, currentUserProvider.currentUser());
    }

    @GetMapping("/attempts/{attemptId}")
    @Operation(summary = "One attempt (the learner who made it, the course trainer, or an admin)")
    public AttemptResultResponse getAttempt(@PathVariable Long attemptId) {
        return attemptService.getAttempt(attemptId, currentUserProvider.currentUser());
    }

    @GetMapping("/assessments/{assessmentId}/attempts")
    @Operation(summary = "All learners' attempts at this quiz, newest first, paged (course trainer or admin)")
    @ApiResponse(responseCode = "400", description = "page < 0 or size not 1-100",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public PageResponse<AttemptResultResponse> attemptsForAssessment(
            @PathVariable Long assessmentId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(attemptService.attemptsForAssessment(
                assessmentId, PageRequest.of(page, size), currentUserProvider.currentUser()));
    }
}
