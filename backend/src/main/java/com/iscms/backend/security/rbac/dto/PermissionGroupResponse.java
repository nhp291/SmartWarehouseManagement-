package com.iscms.backend.security.rbac.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record PermissionGroupResponse(
        @Schema(example = "USER")
        String resource,
        List<PermissionResponse> permissions
) {}
