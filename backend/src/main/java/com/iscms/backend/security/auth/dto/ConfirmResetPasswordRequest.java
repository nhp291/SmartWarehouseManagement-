package com.iscms.backend.security.auth.dto;

import com.iscms.backend.security.auth.validation.ValidPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ConfirmResetPasswordRequest(
        @Schema(description = "Password reset token", example = "raw-reset-token")
        @NotBlank(message = "Reset token is required")
        String token,

        @Schema(description = "New password meeting password policy", example = "NewAdmin@1234")
        @NotBlank(message = "New password is required")
        @ValidPassword
        String newPassword
) {}
