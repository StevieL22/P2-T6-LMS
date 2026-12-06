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
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightDetailResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerInsightResponse;
import com.revature.lms.review.trainerfeedback.application.service.TrainerInsightsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** ADMIN, read-only: every trainer's feedback, and who wrote each answer (abuse cases). No edit or delete endpoints. */
@RestController
@RequestMapping("/api/v1/trainer-feedback/admin")
@Tag(name = "Trainer Feedback - Admin", description = "Trainer insights (read-only)")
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
public class TrainerInsightsController {

    private final TrainerInsightsService service;

    public TrainerInsightsController(TrainerInsightsService service) {
        this.service = service;
    }

    @GetMapping("/insights")
    @Operation(summary = "One row per trainer: answers, averages, last request, trend, Needs attention (overall < 3.0 with 3+ answers)")
    @ApiResponse(responseCode = "200", description = "Trainers, flagged first")
    public List<TrainerInsightResponse> insights(
            @Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
            @Parameter(description = "Only this course") @RequestParam(required = false) Long courseId,
            @Parameter(description = "Requests created on or after (yyyy-MM-dd)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Requests created on or before (yyyy-MM-dd)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Only trainers that need attention") @RequestParam(defaultValue = "false") boolean flaggedOnly) {
        return service.getInsights(FeedbackActors.of(principal), courseId, from, to, flaggedOnly);
    }

    @GetMapping("/trainers/{trainerId}")
    @Operation(summary = "A trainer's requests with every answer and the learner who wrote it")
    @ApiResponse(responseCode = "200", description = "Summary + requests + answers")
    public TrainerInsightDetailResponse trainer(
            @Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
            @PathVariable Long trainerId,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.getTrainerDetail(FeedbackActors.of(principal), trainerId, courseId, from, to);
    }
}
