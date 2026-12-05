package com.revature.lms.content.controller;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import com.revature.lms.content.service.ContentException;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Handles errors only for M3, keeping the public response free of SQL details. */
@RestControllerAdvice(assignableTypes = ContentController.class)
public class ContentErrors {

    @ExceptionHandler(ContentException.class)
    ResponseEntity<ErrorResponse> domain(ContentException error, HttpServletRequest request) {
        return response(error.getStatus(), error.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> invalidFields(MethodArgumentNotValidException error, HttpServletRequest request) {
        Map<String, String> fields = new HashMap<>();
        error.getBindingResult().getFieldErrors()
                .forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return response(HttpStatus.BAD_REQUEST, "Check the highlighted fields.", fields, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ErrorResponse> invalidParameters(HandlerMethodValidationException error, HttpServletRequest request) {
        Map<String, String> fields = new HashMap<>();
        for (var result : error.getParameterValidationResults()) {
            // MVC can group DTO errors with path parameter errors during method validation.
            if (result instanceof ParameterErrors body) {
                body.getFieldErrors().forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
            } else {
                String name = result.getMethodParameter().getParameterName();
                fields.put(name == null ? "parameter" : name, result.getResolvableErrors().getFirst().getDefaultMessage());
            }
        }
        return response(HttpStatus.BAD_REQUEST, "Check the highlighted fields.", fields, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorResponse> malformed(HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Check the request body and resource IDs.", Map.of(), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> conflict(HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, "This change conflicts with existing content. Check the position and reload.",
                Map.of(), request);
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String message, Map<String, String> fieldErrors,
                                                   HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ErrorResponse(Instant.now(), status.value(), status.name(),
                message, request.getRequestURI(), fieldErrors, MDC.get("traceId")));
    }

    record ErrorResponse(Instant timestamp, int status, String code, String message, String path,
                         Map<String, String> fieldErrors, String traceId) {
    }
}
