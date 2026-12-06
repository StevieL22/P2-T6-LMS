package com.revature.lms.review.presentation;

import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.review.application.dto.CourseFeedbackResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.service.TrainerFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Trainers see feedback on their own courses (admins on every course). */
@RestController
@RequestMapping("/api/v1/reviews/trainer/courses")
@Tag(name = "Reviews - Trainer", description = "Feedback on the trainer's own courses")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid body or parameter (VALIDATION_FAILED, MALFORMED_REQUEST, INVALID_PARAMETER, INVALID_SORT, INVALID_PAGE ...)",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: token missing, invalid or expired",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "ACCESS_DENIED (wrong role) or an ownership rule (NOT_ENROLMENT_OWNER, ENROLMENT_NOT_COMPLETED, NOT_REVIEW_OWNER, NOT_COURSE_TRAINER)",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "REVIEW_NOT_FOUND, ENROLMENT_NOT_FOUND or COURSE_NOT_FOUND",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "DUPLICATE_REVIEW or INVALID_STATUS_TRANSITION",
                content = @Content(schema = @Schema(implementation = ReviewErrorResponse.class)))
})
public class TrainerFeedbackController {

    private final TrainerFeedbackService trainerService;

    public TrainerFeedbackController(TrainerFeedbackService trainerService) {
        this.trainerService = trainerService;
    }

    @GetMapping
    @Operation(summary = "Rating summary of each of my courses (TRAINER; ADMIN sees all)")
    @ApiResponse(responseCode = "200", description = "One summary per course")
    public List<RatingSummaryResponse> myCourses(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return trainerService.getMyCourses(ReviewActors.of(principal));
    }

    @GetMapping("/{courseId}")
    @Operation(summary = "Summary and approved reviews of one of my courses (TRAINER owner or ADMIN)")
    @ApiResponse(responseCode = "200", description = "Summary + page of reviews")
    public CourseFeedbackResponse courseFeedback(
            @Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
            @PathVariable Long courseId,
            @Parameter(description = "newest (default), highest or lowest") @RequestParam(required = false) String sort,
            @Parameter(description = "0-based page") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "1-50") @RequestParam(defaultValue = "10") int size) {
        return trainerService.getCourseFeedback(ReviewActors.of(principal), courseId, sort, page, size);
    }
}
