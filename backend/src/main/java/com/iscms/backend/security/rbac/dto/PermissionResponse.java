package com.iscms.backend.security.rbac.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PermissionResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "USER_READ")
        String code,
        @Schema(example = "USER")
        String resource,
        @Schema(example = "READ")
        String action,
        @Schema(example = "View user accounts and details")
        String description
) {}
