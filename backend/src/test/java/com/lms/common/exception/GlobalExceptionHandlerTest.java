package com.revature.lms.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void courseExistsExceptionReturnsConflictAndMessage() {
        ResponseEntity<?> response = handler.handleCourseExists(
                new CourseExistsException("Duplicate course"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Duplicate course", ((java.util.Map<?, ?>) response.getBody()).get("message"));
    }

    @Test
    void courseExistsExceptionStoresMessage() {
        CourseExistsException exception = new CourseExistsException("Already exists");
        assertEquals("Already exists", exception.getMessage());
    }
}
