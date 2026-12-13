package com.iscms.backend.security.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Schema(example = "admin.updated@iscms.local")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 150)
        String email,

        @Schema(example = "System Administrator")
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @Schema(example = "0901234567")
        @Size(max = 30)
        String phone
) {}
