package com.iscms.backend.security.auth.dto;

import com.iscms.backend.security.user.entity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;

public record CurrentUserResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "admin")
        String username,
        @Schema(example = "admin@iscms.local")
        String email,
        @Schema(example = "System Administrator")
        String fullName,
        @Schema(example = "0901234567")
        String phone,
        @Schema(example = "ACTIVE")
        UserStatus status,
        @Schema(example = "[\"ADMIN\"]")
        Set<String> roles,
        @Schema(example = "[\"USER_READ\", \"USER_CREATE\"]")
        Set<String> permissions
) {}
