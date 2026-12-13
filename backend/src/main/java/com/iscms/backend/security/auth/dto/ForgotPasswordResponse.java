package com.iscms.backend.security.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ForgotPasswordResponse(
        @Schema(example = "If an active account exists for this email, password reset instructions have been generated.")
        String message,
        @Schema(description = "Raw reset token (exposed only in non-prod profiles for dev/testing; null in prod)", nullable = true)
        String resetToken
) {}
