package com.iscms.backend.security.user.dto;

import com.iscms.backend.security.user.entity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
        @Schema(example = "2")
        Long id,
        @Schema(example = "wh_manager01")
        String username,
        @Schema(example = "manager01@iscms.local")
        String email,
        @Schema(example = "Nguyen Van A")
        String fullName,
        @Schema(example = "0901234567")
        String phone,
        @Schema(example = "ACTIVE")
        UserStatus status,
        @Schema(example = "[\"WAREHOUSE_MANAGER\"]")
        Set<String> roles,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
