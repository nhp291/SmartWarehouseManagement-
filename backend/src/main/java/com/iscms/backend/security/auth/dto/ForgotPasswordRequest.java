package com.iscms.backend.security.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordRequest(
        @Schema(description = "Registered email address", example = "admin@iscms.local")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email
) {}
