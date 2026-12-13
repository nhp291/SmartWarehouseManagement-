package com.iscms.backend.security.rbac.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record CreateRoleRequest(
        @Schema(example = "INVENTORY_AUDITOR")
        @NotBlank(message = "Role code is required")
        @Size(min = 2, max = 50)
        @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "Role code must be uppercase alphanumeric with underscores")
        String code,

        @Schema(example = "Inventory Auditor")
        @NotBlank(message = "Role name is required")
        @Size(max = 100)
        String name,

        @Schema(example = "Can inspect users and role permissions for compliance")
        @Size(max = 255)
        String description,

        @Schema(example = "[\"USER_READ\", \"ROLE_READ\"]")
        Set<String> permissionCodes
) {}
