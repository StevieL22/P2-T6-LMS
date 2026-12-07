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
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackRequestCreateRequest;
import com.revature.lms.review.trainerfeedback.application.dto.TeachingFeedbackResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerFeedbackCourseResponse;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackRequestService;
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

/** TRAINER: ask the learners of the trainer's own courses for anonymous teaching feedback, and read the results. */
@RestController
@RequestMapping("/api/v1/trainer-feedback/trainer")
@Tag(name = "Trainer Feedback - Trainer", description = "Request and read anonymous feedback on my teaching")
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
public class TrainerFeedbackRequestController {

    private final FeedbackRequestService service;

    public TrainerFeedbackRequestController(FeedbackRequestService service) {
        this.service = service;
    }

    @GetMapping("/courses")
    @Operation(summary = "My active courses, each with its open feedback request (if any)")
    @ApiResponse(responseCode = "200", description = "One entry per course")
    public List<TrainerFeedbackCourseResponse> myCourses(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return service.getMyCourses(FeedbackActors.of(principal));
    }

    @GetMapping("/requests")
    @Operation(summary = "My feedback requests, newest first, with anonymous results (3+ answers)")
    @ApiResponse(responseCode = "200", description = "Requests with counts, averages and anonymous comments")
    public List<TeachingFeedbackResponse> myRequests(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return service.getMyRequests(FeedbackActors.of(principal));
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Request feedback on one of my courses (one open request per course); notifies its learners")
    @ApiResponse(responseCode = "201", description = "Request opened")
    public TeachingFeedbackResponse create(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                           @Valid @RequestBody FeedbackRequestCreateRequest body) {
        return service.create(FeedbackActors.of(principal), body);
    }

    @PostMapping("/requests/{requestId}/close")
    @Operation(summary = "Close my open request early")
    @ApiResponse(responseCode = "200", description = "Request closed")
    public TeachingFeedbackResponse close(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                          @PathVariable Long requestId) {
        return service.close(FeedbackActors.of(principal), requestId);
    }

    @GetMapping("/requests/{requestId}/results")
    @Operation(summary = "Anonymous results of one of my requests (averages and comments only from 3 answers)")
    @ApiResponse(responseCode = "200", description = "Results without any learner identity")
    public TeachingFeedbackResponse results(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                            @PathVariable Long requestId) {
        return service.getResults(FeedbackActors.of(principal), requestId);
    }
}
