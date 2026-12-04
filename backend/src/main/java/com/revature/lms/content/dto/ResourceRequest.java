package com.revature.lms.content.dto;

import com.revature.lms.content.domain.ResourceType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Basic resource fields. The service will check which URLs are allowed. */
public record ResourceRequest(
        @NotBlank String title,
        @NotNull ResourceType resourceType,
        @NotBlank String resourceUrl,
        @NotNull @Positive Long position
) {
}
