package com.revature.lms.review.presentation;

import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.review.application.dto.ModerationStatsResponse;
import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.RejectReviewRequest;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.service.ReviewModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin moderation of reviews. */
@RestController
@RequestMapping("/api/v1/reviews")
@Tag(name = "Reviews - Moderation", description = "Admins approve or reject reviews")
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
public class ReviewModerationController {

    private final ReviewModerationService moderationService;

    public ReviewModerationController(ReviewModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @GetMapping("/moderation")
    @Operation(summary = "Moderation queue (ADMIN), oldest first, filtered by status")
    @ApiResponse(responseCode = "200", description = "A page of reviews")
    public PageResponse<ReviewResponse> queue(
            @Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
            @Parameter(description = "PENDING (default), APPROVED, REJECTED or ALL") @RequestParam(required = false) String status,
            @Parameter(description = "0-based page") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "1-50") @RequestParam(defaultValue = "20") int size) {
        return moderationService.getQueue(ReviewActors.of(principal), status, page, size);
    }

    @GetMapping("/moderation/stats")
    @Operation(summary = "Number of reviews per status (ADMIN stat cards)")
    @ApiResponse(responseCode = "200", description = "Counts")
    public ModerationStatsResponse stats(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return moderationService.getStats(ReviewActors.of(principal));
    }

    @PatchMapping("/{reviewId}/approve")
    @Operation(summary = "Approve a review (ADMIN) - it becomes public; the learner is notified")
    @ApiResponse(responseCode = "200", description = "Review approved")
    public ReviewResponse approve(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                  @PathVariable Long reviewId) {
        return moderationService.approve(ReviewActors.of(principal), reviewId);
    }

    @PatchMapping("/{reviewId}/reject")
    @Operation(summary = "Reject a review with a reason (ADMIN); the learner is notified")
    @ApiResponse(responseCode = "200", description = "Review rejected")
    public ReviewResponse reject(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                 @PathVariable Long reviewId,
                                 @Valid @RequestBody RejectReviewRequest request) {
        return moderationService.reject(ReviewActors.of(principal), reviewId, request);
    }
}
