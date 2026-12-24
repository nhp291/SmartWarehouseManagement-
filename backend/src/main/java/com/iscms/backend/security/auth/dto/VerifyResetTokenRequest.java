package com.iscms.backend.security.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyResetTokenRequest(
        @NotBlank(message = "Reset code is required")
        String token
) {
}
