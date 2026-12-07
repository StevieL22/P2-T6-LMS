package com.revature.lms.enrolment.controller;

import com.revature.lms.assessment.controller.AssessmentController;
import com.revature.lms.common.exception.M4Exception;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.MissingRequestValueException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@RestControllerAdvice(assignableTypes = {EnrolmentController.class, AssessmentController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class M4ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(M4ApiExceptionHandler.class);
    private static final Pattern SAFE_TRACE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    @ExceptionHandler(M4Exception.class)
    public ResponseEntity<M4ErrorResponse> handleDomain(M4Exception error, HttpServletRequest request,
                                                         HttpServletResponse response) {
        return build(error.getStatus(), error.getCode(), error.getMessage(), List.of(), request, response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<M4ErrorResponse> handleBodyValidation(MethodArgumentNotValidException error,
                                                                 HttpServletRequest request,
                                                                 HttpServletResponse response) {
        List<M4FieldError> fields = error.getBindingResult().getFieldErrors().stream()
                .map(field -> new M4FieldError(field.getField(),
                        field.getDefaultMessage() == null ? "Invalid value." : field.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed.",
                fields, request, response);
    }

    @ExceptionHandler({HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
            MissingRequestValueException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<M4ErrorResponse> handleInvalidInput(Exception error, HttpServletRequest request,
                                                               HttpServletResponse response) {
        return build(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER",
                "A path, query parameter, or request body is invalid.", List.of(), request, response);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<M4ErrorResponse> handleConflict(DataIntegrityViolationException error,
                                                           HttpServletRequest request,
                                                           HttpServletResponse response) {
        return build(HttpStatus.CONFLICT, "RESOURCE_CONFLICT",
                "This change conflicts with existing data.", List.of(), request, response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<M4ErrorResponse> handleUnexpected(Exception error, HttpServletRequest request,
                                                             HttpServletResponse response) {
        String traceId = traceId(request, response);
        log.error("Unexpected M4 error for {} {}, traceId={}", request.getMethod(), request.getRequestURI(), traceId, error);
        return ResponseEntity.internalServerError().body(new M4ErrorResponse(Instant.now(), 500,
                "Internal Server Error", "INTERNAL_ERROR", "An unexpected server error occurred.",
                request.getRequestURI(), List.of(), traceId));
    }

    private ResponseEntity<M4ErrorResponse> build(HttpStatus status, String code, String message,
                                                   List<M4FieldError> fields, HttpServletRequest request,
                                                   HttpServletResponse response) {
        String traceId = traceId(request, response);
        M4ErrorResponse body = new M4ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
                code, message, request.getRequestURI(), fields, traceId);
        return ResponseEntity.status(status).body(body);
    }

    private String traceId(HttpServletRequest request, HttpServletResponse response) {
        Object existing = request.getAttribute(M4ApiExceptionHandler.class.getName());
        String id;
        if (existing instanceof String value) {
            id = value;
        } else {
            String incoming = request.getHeader("X-Trace-Id");
            id = incoming != null && SAFE_TRACE_ID.matcher(incoming).matches()
                    ? incoming : UUID.randomUUID().toString();
            request.setAttribute(M4ApiExceptionHandler.class.getName(), id);
        }
        response.setHeader("X-Trace-Id", id);
        return id;
    }

    public record M4ErrorResponse(
            Instant timestamp,
            int status,
            String error,
            String code,
            String message,
            String path,
            List<M4FieldError> fieldErrors,
            String traceId
    ) {
    }

    public record M4FieldError(String field, String message) {
    }
}
