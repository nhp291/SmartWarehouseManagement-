package com.iscms.backend.security.user.dto;

import com.iscms.backend.security.user.entity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @Schema(example = "INACTIVE")
        @NotNull(message = "Status is required")
        UserStatus status
) {}
