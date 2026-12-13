package com.iscms.backend.security.rbac.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record AssignRolePermissionsRequest(
        @Schema(example = "[\"USER_READ\", \"ROLE_READ\", \"PERMISSION_READ\"]")
        @NotNull(message = "permissionCodes must not be null")
        Set<String> permissionCodes
) {}
