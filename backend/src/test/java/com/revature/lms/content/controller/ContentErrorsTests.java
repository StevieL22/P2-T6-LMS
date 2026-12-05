package com.revature.lms.content.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

class ContentErrorsTests {

    @Test
    void reportsBindingFieldsAndReturnsSafeConflictMessage() throws NoSuchMethodException {
        var advice = new ContentErrors();
        var request = new MockHttpServletRequest("POST", "/api/v1/courses/1/content/modules");
        var method = ContentController.class.getMethods();
        var createModule = java.util.Arrays.stream(method)
                .filter(candidate -> candidate.getName().equals("createModule")).findFirst().orElseThrow();
        var binding = new BeanPropertyBindingResult(null, "moduleRequest");
        binding.addError(new FieldError("moduleRequest", "title", "must not be blank"));
        var invalid = advice.invalidFields(
                new MethodArgumentNotValidException(new MethodParameter(createModule, 1), binding), request);

        assertThat(invalid.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(invalid.getBody().fieldErrors()).containsEntry("title", "must not be blank");
        var conflict = advice.conflict(request);
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflict.getBody().message()).contains("Check the position");
    }
}
