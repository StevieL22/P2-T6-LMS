package com.revature.lms.identity.application.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateAccountStatusRequest(
    @NotNull Boolean active
) {
}
