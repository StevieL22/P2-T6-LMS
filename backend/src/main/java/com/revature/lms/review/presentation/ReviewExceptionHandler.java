package com.revature.lms.review.presentation;

import com.revature.lms.review.exception.ReviewException;
import com.revature.lms.review.trainerfeedback.presentation.LearnerFeedbackController;
import com.revature.lms.review.trainerfeedback.presentation.TrainerFeedbackRequestController;
import com.revature.lms.review.trainerfeedback.presentation.TrainerInsightsController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Error JSON for the review controllers ONLY (assignableTypes), checked before M1's global handler
 * (HIGHEST_PRECEDENCE) - the same pattern as M6's NotificationExceptionHandler. Other modules' errors
 * are never touched. Unexpected errors are logged with the trace id and answered without details.
 */
@RestControllerAdvice(assignableTypes = {ReviewController.class, CourseReviewController.class,
        ReviewModerationController.class, TrainerFeedbackController.class,
        TrainerFeedbackRequestController.class, LearnerFeedbackController.class, TrainerInsightsController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReviewExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ReviewExceptionHandler.class);

    @ExceptionHandler(ReviewException.class)
    public ResponseEntity<ReviewErrorResponse> handleReview(ReviewException e, HttpServletRequest req, HttpServletResponse res) {
        return build(e.getStatus(), e.getCode(), e.getMessage(), Map.of(), req, res);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ReviewErrorResponse> handleInvalidBody(MethodArgumentNotValidException e,
                                                                 HttpServletRequest req, HttpServletResponse res) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage());
        }
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed.", fields, req, res);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ReviewErrorResponse> handleUnreadable(HttpMessageNotReadableException e,
                                                                HttpServletRequest req, HttpServletResponse res) {
        return build(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Request body is missing or is not valid JSON.", Map.of(), req, res);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            HandlerMethodValidationException.class})
    public ResponseEntity<ReviewErrorResponse> handleBadParameter(Exception e, HttpServletRequest req, HttpServletResponse res) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "A path or query parameter is missing or has the wrong type.",
                Map.of(), req, res);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ReviewErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException e,
                                                               HttpServletRequest req, HttpServletResponse res) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "Send the body as application/json.",
                Map.of(), req, res);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ReviewErrorResponse> handleMethod(HttpRequestMethodNotSupportedException e,
                                                            HttpServletRequest req, HttpServletResponse res) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "This HTTP method is not supported here.",
                Map.of(), req, res);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ReviewErrorResponse> handleAccessDenied(AccessDeniedException e,
                                                                  HttpServletRequest req, HttpServletResponse res) {
        return build(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You do not have permission to do this.", Map.of(), req, res);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ReviewErrorResponse> handleUnexpected(Exception e, HttpServletRequest req, HttpServletResponse res) {
        ResponseEntity<ReviewErrorResponse> response = build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred. Quote the trace id if you report it.", Map.of(), req, res);
        log.error("Unexpected review error, traceId={}", response.getBody().traceId(), e);
        return response;
    }

    private static ResponseEntity<ReviewErrorResponse> build(HttpStatus status, String code, String message,
                                                             Map<String, String> fields, HttpServletRequest req,
                                                             HttpServletResponse res) {
        String traceId = ReviewTraceIds.resolve(req, res);
        return ResponseEntity.status(status).body(new ReviewErrorResponse(Instant.now(), status.value(),
                status.getReasonPhrase(), code, message, req.getRequestURI(), fields, traceId));
    }
}
