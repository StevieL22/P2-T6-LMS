package com.revature.lms.content.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Fields shared by module creation and full updates. The course ID comes from the route. */
public record ModuleRequest(
        @NotBlank @Size(max = 50) String title,
        String description,
        @NotNull @Positive Long position
) {
}
