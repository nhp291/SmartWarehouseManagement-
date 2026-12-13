package com.iscms.backend.security.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record AssignUserRolesRequest(
        @Schema(example = "[\"WAREHOUSE_MANAGER\", \"VIEWER\"]")
        @NotEmpty(message = "At least one role code is required")
        Set<String> roleCodes
) {}
