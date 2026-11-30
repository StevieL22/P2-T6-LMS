package com.revature.lms.enrolment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** One answer choice for a question. */
public record OptionRequest(
        @NotBlank @Size(max = 500) String text,
        boolean correct
) {}
