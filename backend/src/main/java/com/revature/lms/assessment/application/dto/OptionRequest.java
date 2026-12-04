package com.revature.lms.assessment.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** One answer choice sent by the trainer. */
public record OptionRequest(
        @NotBlank @Size(max = 500) String text,
        boolean correct
) {
}
