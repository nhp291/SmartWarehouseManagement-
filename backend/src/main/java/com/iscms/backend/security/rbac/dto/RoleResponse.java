package com.iscms.backend.security.rbac.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Set;

public record RoleResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "ADMIN")
        String code,
        @Schema(example = "System Administrator")
        String name,
        @Schema(example = "Full system administration and access control")
        String description,
        @Schema(example = "true")
        boolean system,
        @Schema(example = "[\"USER_READ\", \"USER_CREATE\"]")
        Set<String> permissions,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
