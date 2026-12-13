package com.iscms.backend.security.rbac.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.security.rbac.dto.PermissionGroupResponse;
import com.iscms.backend.security.rbac.service.PermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/permissions")
@RequiredArgsConstructor
@Tag(name = "Permission Management", description = "Read-only permission catalog grouped by resource")
public class PermissionController {

    private final PermissionService permissionService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISSION_READ')")
    @Operation(summary = "List all permissions grouped by resource", description = "Requires authority PERMISSION_READ.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Permissions retrieved"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN")
    })
    public ResponseEntity<ApiResponse<List<PermissionGroupResponse>>> listPermissions() {
        return ResponseEntity.ok(ApiResponse.ok(permissionService.listPermissionsGrouped()));
    }
}
