package com.revature.lms.enrolment.controller;

import com.revature.lms.assessment.dto.AssessmentDtos.CreateAssessmentRequest;
import com.revature.lms.common.exception.M4Exception;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class M4ApiExceptionHandlerTest {

    private final M4ApiExceptionHandler handler = new M4ApiExceptionHandler();

    @Test
    void mapsDomainErrorsAndReusesTraceIds() {
        MockHttpServletRequest request = request();
        request.addHeader("X-Trace-Id", "safe-trace-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        var result = handler.handleDomain(M4Exception.forbidden("NOT_ALLOWED", "Not allowed."),
                request, response);

        assertEquals(HttpStatus.FORBIDDEN, result.getStatusCode());
        assertEquals("NOT_ALLOWED", result.getBody().code());
        assertEquals("safe-trace-123", result.getBody().traceId());
        assertEquals("safe-trace-123", response.getHeader("X-Trace-Id"));

        var secondResult = handler.handleInvalidInput(new IllegalArgumentException(), request, response);
        assertEquals("safe-trace-123", secondResult.getBody().traceId());
    }

    @Test
    void mapsRequestValidationErrorsAndProvidesFallbackMessages() throws Exception {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
        binding.addError(new FieldError("request", "title", "Title is required."));
        binding.addError(new FieldError("request", "description", null, false, null, null, null));
        MethodParameter parameter = new MethodParameter(
                getClass().getDeclaredMethod("validationTarget", CreateAssessmentRequest.class), 0);
        MethodArgumentNotValidException error = new MethodArgumentNotValidException(parameter, binding);

        var result = handler.handleBodyValidation(error, request(), new MockHttpServletResponse());

        assertEquals(HttpStatus.BAD_REQUEST, result.getStatusCode());
        assertEquals("VALIDATION_FAILED", result.getBody().code());
        assertEquals("Title is required.", result.getBody().fieldErrors().get(0).message());
        assertEquals("Invalid value.", result.getBody().fieldErrors().get(1).message());
    }

    @Test
    void mapsDataConflictsToConflictResponses() {
        var result = handler.handleConflict(new DataIntegrityViolationException("duplicate"),
                request(), new MockHttpServletResponse());

        assertEquals(HttpStatus.CONFLICT, result.getStatusCode());
        assertEquals("RESOURCE_CONFLICT", result.getBody().code());
    }

    @Test
    void mapsUnexpectedErrorsToSafeInternalErrors() {
        MockHttpServletRequest request = request();
        request.addHeader("X-Trace-Id", "not a safe id");
        MockHttpServletResponse response = new MockHttpServletResponse();

        var result = handler.handleUnexpected(new IllegalStateException("private detail"), request, response);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, result.getStatusCode());
        assertEquals("INTERNAL_ERROR", result.getBody().code());
        assertFalse(result.getBody().message().contains("private detail"));
        assertNotNull(response.getHeader("X-Trace-Id"));
        assertTrue(Pattern.matches("[A-Za-z0-9-]{1,64}", response.getHeader("X-Trace-Id")));
    }

    private MockHttpServletRequest request() {
        return new MockHttpServletRequest("GET", "/api/v1/assessments/3");
    }

    private void validationTarget(CreateAssessmentRequest request) {
    }
}
