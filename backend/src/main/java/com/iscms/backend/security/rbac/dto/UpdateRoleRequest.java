package com.iscms.backend.security.rbac.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateRoleRequest(
        @Schema(example = "Inventory Compliance Auditor")
        @NotBlank(message = "Role name is required")
        @Size(max = 100)
        String name,

        @Schema(example = "Updated description")
        @Size(max = 255)
        String description
) {}
