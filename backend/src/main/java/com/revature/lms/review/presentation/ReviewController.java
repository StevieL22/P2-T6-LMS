package com.revature.lms.review.presentation;

import com.revature.lms.identity.security.LmsUserPrincipal;
import com.revature.lms.review.application.dto.ReviewRequest;
import com.revature.lms.review.application.dto.ReviewResponse;
import com.revature.lms.review.application.dto.EligibleEnrolmentResponse;
import com.revature.lms.review.application.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Learner endpoints: write, edit, delete and list own reviews. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reviews - Learner", description = "Learners review courses they have completed")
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
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/enrolments/{enrolmentId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Write a review for a completed enrolment (LEARNER, own enrolment)",
            description = "Starts as PENDING until an admin approves it. One review per enrolment (409).")
    @ApiResponse(responseCode = "201", description = "Review created (PENDING)")
    public ReviewResponse create(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                 @PathVariable Long enrolmentId,
                                 @Valid @RequestBody ReviewRequest request) {
        return reviewService.createReview(ReviewActors.of(principal), enrolmentId, request);
    }

    @GetMapping("/reviews/me")
    @Operation(summary = "My reviews, every status, newest first (LEARNER)")
    @ApiResponse(responseCode = "200", description = "The learner's active reviews, with rejection reasons")
    public List<ReviewResponse> myReviews(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return reviewService.getMyReviews(ReviewActors.of(principal));
    }

    @GetMapping("/reviews/eligible")
    @Operation(summary = "Courses I can review (LEARNER): my enrolments with course, trainer and review state, in one call",
            description = "canReview = COMPLETED and not reviewed yet. ACTIVE enrolments are listed with canReview=false "
                    + "so the page can explain why. Cancelled enrolments are left out.")
    @ApiResponse(responseCode = "200", description = "Completed enrolments first, then the ones in progress")
    public List<EligibleEnrolmentResponse> eligibleEnrolments(
            @Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal) {
        return reviewService.getEligibleEnrolments(ReviewActors.of(principal));
    }

    @PutMapping("/reviews/{reviewId}")
    @Operation(summary = "Edit my review (LEARNER, owner) - it goes back to PENDING")
    @ApiResponse(responseCode = "200", description = "Review updated (PENDING again)")
    public ReviewResponse update(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                                 @PathVariable Long reviewId,
                                 @Valid @RequestBody ReviewRequest request) {
        return reviewService.updateReview(ReviewActors.of(principal), reviewId, request);
    }

    @DeleteMapping("/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a review (LEARNER owner or ADMIN) - soft delete")
    @ApiResponse(responseCode = "204", description = "Review deleted")
    public void delete(@Parameter(hidden = true) @AuthenticationPrincipal LmsUserPrincipal principal,
                       @PathVariable Long reviewId) {
        reviewService.deleteReview(ReviewActors.of(principal), reviewId);
    }
}
