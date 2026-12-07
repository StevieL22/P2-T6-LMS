package com.revature.lms.review.presentation;

import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.PublicReviewResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public course reviews and rating summary: no login needed (a token is optional). */
@RestController
@RequestMapping("/api/v1/courses/{courseId}")
@Tag(name = "Reviews - Public", description = "Approved reviews and rating summary of a course (no login needed)")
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
public class CourseReviewController {

    private final ReviewService reviewService;

    public CourseReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/reviews")
    @Operation(summary = "Approved reviews of a course (public), sorted and paginated")
    @ApiResponse(responseCode = "200", description = "A page of approved reviews")
    public PageResponse<PublicReviewResponse> courseReviews(
            @PathVariable Long courseId,
            @Parameter(description = "newest (default), highest or lowest") @RequestParam(required = false) String sort,
            @Parameter(description = "0-based page") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "1-50") @RequestParam(defaultValue = "10") int size) {
        return reviewService.getCourseReviews(courseId, sort, page, size);
    }

    @GetMapping("/rating-summary")
    @Operation(summary = "Rating summary of a course (public): average, count, 1-5 star breakdown")
    @ApiResponse(responseCode = "200", description = "Summary of approved reviews")
    public RatingSummaryResponse ratingSummary(@PathVariable Long courseId) {
        return reviewService.getRatingSummary(courseId);
    }
}
