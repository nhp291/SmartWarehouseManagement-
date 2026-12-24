package com.iscms.backend.security.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(description = "Username or email address", example = "admin")
        @NotBlank(message = "Identifier (username or email) is required")
        String identifier,

        @Schema(description = "User password", example = "Admin@123456")
        @NotBlank(message = "Password is required")
        String password
) {}
