package com.revature.lms.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import com.revature.lms.content.domain.LessonType;
import com.revature.lms.content.domain.ResourceType;
import com.revature.lms.content.dto.LessonRequest;
import com.revature.lms.content.dto.ModuleRequest;
import com.revature.lms.content.dto.ReorderRequest;
import com.revature.lms.content.dto.ResourceRequest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.Test;

class ContentDtoValidationTests {

    @Test
    void validRequestsPassStructuralValidation() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new ModuleRequest("M".repeat(50), null, 1L))).isEmpty();
            assertThat(validator.validate(new LessonRequest("Lesson", null, LessonType.TEXT, 1L, false))).isEmpty();
            assertThat(validator.validate(new ResourceRequest("Guide", ResourceType.DOCUMENT,
                    "https://example.com/guide", 1L))).isEmpty();
            assertThat(validator.validate(new ReorderRequest(List.of(2L, 1L)))).isEmpty();
        }
    }

    @Test
    void invalidModuleLessonAndResourceFieldsAreReported() {
        assertThat(invalidFields(new ModuleRequest("M".repeat(51), null, 0L)))
                .containsExactlyInAnyOrder("title", "position");
        assertThat(invalidFields(new LessonRequest(" ", null, null, -1L, null)))
                .containsExactlyInAnyOrder("title", "lessonType", "position", "required");
        assertThat(invalidFields(new ResourceRequest("", null, " ", null)))
                .containsExactlyInAnyOrder("title", "resourceType", "resourceUrl", "position");
    }

    @Test
    void reorderRejectsMissingEmptyAndInvalidIds() {
        assertThat(invalidFields(new ReorderRequest(null))).containsExactly("orderedIds");
        assertThat(invalidFields(new ReorderRequest(List.of()))).containsExactly("orderedIds");
        assertThat(invalidFields(new ReorderRequest(Arrays.asList(null, 0L))))
                .allMatch(path -> path.startsWith("orderedIds")).hasSize(2);
    }

    private List<String> invalidFields(Object request) {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(request).stream()
                    .map(ConstraintViolation::getPropertyPath)
                    .map(Object::toString)
                    .toList();
        }
    }
}
