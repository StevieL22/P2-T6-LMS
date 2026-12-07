package com.revature.lms.review.trainerfeedback.presentation;

import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.review.presentation.ReviewErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackSubmissionRequest;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackThanksResponse;
import com.revature.lms.review.trainerfeedback.application.dto.LearnerFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackAnswerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** LEARNER: see my trainers' open feedback requests and answer each once. Learners never read results. */
@RestController
@RequestMapping("/api/v1/trainer-feedback/learner")
@Tag(name = "Trainer Feedback - Learner", description = "Answer my trainers' feedback requests (anonymous to the trainer)")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED, MALFORMED_REQUEST, INVALID_PARAMETER, INVALID_CLOSE_DATE, INVALID_RATING, COMMENT_TOO_LONG, INVALID_DATE_RANGE",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: token missing, invalid or expired",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "ACCESS_DENIED (wrong role) or NOT_COURSE_TRAINER, NOT_REQUEST_OWNER, NOT_ENROLLED_IN_COURSE",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "FEEDBACK_REQUEST_NOT_FOUND, COURSE_NOT_FOUND or TRAINER_NOT_FOUND",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "FEEDBACK_REQUEST_ALREADY_OPEN, FEEDBACK_REQUEST_CLOSED or DUPLICATE_FEEDBACK",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class)))
})
public class LearnerFeedbackController {

    private final FeedbackAnswerService service;

    public LearnerFeedbackController(FeedbackAnswerService service) {
        this.service = service;
    }

    @GetMapping("/requests")
    @Operation(summary = "Open feedback requests on the learner's ACTIVE or COMPLETED courses, with 'answered'")
    @ApiResponse(responseCode = "200", description = "Open requests, newest first")
    public List<LearnerFeedbackRequestResponse> openRequests(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return service.getMyOpenRequests(FeedbackActors.of(principal));
    }

    @PostMapping("/requests/{requestId}/responses")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Answer a feedback request once (overall required, other categories optional, comment max 1000)")
    @ApiResponse(responseCode = "201", description = "Answer saved")
    public FeedbackThanksResponse answer(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                         @PathVariable Long requestId, @Valid @RequestBody FeedbackSubmissionRequest body) {
        return service.submit(FeedbackActors.of(principal), requestId, body);
    }
}
