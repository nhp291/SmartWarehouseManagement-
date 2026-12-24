package com.iscms.backend.security.auth.dto;

import com.iscms.backend.security.auth.validation.ValidPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
        @Schema(description = "Current password", example = "Admin@123456")
        @NotBlank(message = "Current password is required")
        String currentPassword,

        @Schema(description = "New password (min 8 chars, uppercase, lowercase, digit)", example = "NewAdmin@1234")
        @NotBlank(message = "New password is required")
        @ValidPassword
        String newPassword
) {}
