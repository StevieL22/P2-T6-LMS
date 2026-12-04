package com.revature.lms.assessment.presentation;

import com.revature.lms.assessment.exception.AssessmentException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Turns every exception from the assessment controllers into the ApiError format.
 * Limited to this module's package, so other modules' errors are not affected.
 */
@RestControllerAdvice(basePackages = "com.revature.lms.assessment")
public class AssessmentExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AssessmentExceptionHandler.class);

    /** Our own business errors already carry their HTTP status and code (404 / 403 / 409 / 400). */
    @ExceptionHandler(AssessmentException.class)
    public ResponseEntity<ApiError> handleAssessment(AssessmentException ex, HttpServletRequest request) {
        return respond(ApiError.of(ex.getStatus().value(), ex.getCode(), ex.getMessage(), request));
    }

    /** @Valid on a request body failed: list every bad field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleInvalidBody(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ApiError.FieldError> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiError.FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        return respond(ApiError.of(400, "VALIDATION_FAILED", "The request has invalid fields.", request, fields));
    }

    /** A rule on a URL/query parameter failed, e.g. size=101. */
    @ExceptionHandler({HandlerMethodValidationException.class, ConstraintViolationException.class,
            MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiError> handleInvalidParameter(Exception ex, HttpServletRequest request) {
        return respond(ApiError.of(400, "INVALID_PARAMETER", "A path or query parameter is missing or invalid.", request));
    }

    /** The body is not valid JSON or has the wrong types. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return respond(ApiError.of(400, "MALFORMED_REQUEST", "The request body could not be read as JSON.", request));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return respond(ApiError.of(405, "METHOD_NOT_ALLOWED", ex.getMessage(), request));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return respond(ApiError.of(415, "UNSUPPORTED_MEDIA_TYPE", "Send the body as application/json.", request));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return respond(ApiError.of(401, "UNAUTHENTICATED", "Authentication is required or the token is invalid.", request));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return respond(ApiError.of(403, "ACCESS_DENIED", "You do not have permission to do this.", request));
    }

    /** Anything unexpected: log the details (with the trace id), but never send them to the caller. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        ApiError error = ApiError.of(500, "INTERNAL_ERROR", "Something went wrong. Quote the traceId if you report it.", request);
        log.error("Unexpected error on {} (traceId {})", error.path(), error.traceId(), ex);
        return respond(error);
    }

    private static ResponseEntity<ApiError> respond(ApiError error) {
        return ResponseEntity.status(HttpStatus.valueOf(error.status())).body(error);
    }
}
