package com.iscms.backend.security.user.dto;

import com.iscms.backend.security.auth.validation.ValidPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ResetPasswordRequest(
        @Schema(example = "ResetPass@123")
        @NotBlank(message = "New password is required")
        @ValidPassword
        String newPassword
) {}
