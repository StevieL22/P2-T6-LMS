package com.revature.lms.review.presentation;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

/**
 * The one error format of the review module. It keeps develop's (M1's) field names - timestamp,
 * status, error, message, path, validationErrors - so the shared frontend error helper reads it, and
 * adds the HLD's machine-readable "code" and a "traceId" (also sent as the X-Trace-Id header).
 */
@Schema(name = "ReviewErrorResponse", description = "Error body of every review endpoint")
public record ReviewErrorResponse(
        @Schema(example = "2026-12-04T12:00:00Z") Instant timestamp,
        @Schema(example = "409") int status,
        @Schema(example = "Conflict") String error,
        @Schema(example = "DUPLICATE_REVIEW") String code,
        @Schema(example = "You have already reviewed this course. Edit your existing review instead.") String message,
        @Schema(example = "/api/v1/enrolments/11/reviews") String path,
        @Schema(description = "field -> message, empty unless code is VALIDATION_FAILED") Map<String, String> validationErrors,
        @Schema(example = "3f2b9c1e-8d4a-4c55-9a51-0c2f6f1d2e77") String traceId) {
}
