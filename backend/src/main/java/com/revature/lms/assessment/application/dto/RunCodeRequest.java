package com.revature.lms.assessment.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of "Run samples": the learner's current code. */
public record RunCodeRequest(@NotBlank @Size(max = 20_000) String code) {
}
