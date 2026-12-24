package com.iscms.backend.security.user.controller;

import com.iscms.backend.audit.dto.LoginHistoryItem;
import com.iscms.backend.audit.service.AuditQueryService;
import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.user.dto.AssignUserRolesRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.security.user.dto.ResetPasswordRequest;
import com.iscms.backend.security.user.dto.UpdateUserRequest;
import com.iscms.backend.security.user.dto.UpdateUserStatusRequest;
import com.iscms.backend.security.user.dto.UserResponse;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "User administration, status control, role assignment, and password reset")
public class UserController {

    private final UserService userService;
    private final AuditQueryService auditQueryService;

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    @Operation(summary = "List users with pagination and filtering", description = "Requires authority USER_READ. Supports search by keyword (username, email, fullName), status, and roleCode.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Users retrieved"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN")
    })
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> listUsers(
            @Parameter(description = "Keyword matching username, email, or fullName", example = "admin")
            @RequestParam(required = false) String keyword,
            @Parameter(description = "Filter by user status", example = "ACTIVE")
            @RequestParam(required = false) UserStatus status,
            @Parameter(description = "Filter by role code", example = "ADMIN")
            @RequestParam(required = false) String roleCode,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(userService.listUsers(keyword, status, roleCode, pageable)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_READ')")
    @Operation(summary = "Get user by ID", description = "Requires authority USER_READ.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "ERR_NOT_FOUND")
    })
    public ResponseEntity<ApiResponse<UserResponse>> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getUser(id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_CREATE')")
    @Operation(summary = "Create a new user", description = "Requires authority USER_CREATE.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "User created"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "ERR_NOT_FOUND - Role code not found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "ERR_CONFLICT - Duplicate username or email")
    })
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @Valid @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        UserResponse created = userService.createUser(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("User created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    @Operation(summary = "Update user profile", description = "Requires authority USER_UPDATE.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User updated"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "ERR_NOT_FOUND"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "ERR_CONFLICT - Duplicate email")
    })
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("User updated successfully", userService.updateUser(id, request, actor)));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('USER_LOCK')")
    @Operation(summary = "Change user status (ACTIVE/INACTIVE/LOCKED)", description = "Requires authority USER_LOCK. Cannot deactivate/lock self or the last active ADMIN.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Status updated"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "ERR_NOT_FOUND"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "ERR_BUSINESS_RULE - Self-lock or last active ADMIN")
    })
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("User status updated", userService.updateStatus(id, request, actor)));
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('USER_ROLE_ASSIGN')")
    @Operation(summary = "Assign roles to a user", description = "Requires authority USER_ROLE_ASSIGN. Cannot remove ADMIN role from the last active ADMIN.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Roles updated"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "ERR_NOT_FOUND"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "ERR_BUSINESS_RULE - Last active ADMIN protection")
    })
    public ResponseEntity<ApiResponse<UserResponse>> assignRoles(
            @PathVariable Long id,
            @Valid @RequestBody AssignUserRolesRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("User roles updated", userService.assignRoles(id, request, actor)));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('USER_RESET_PASSWORD')")
    @Operation(summary = "Reset password for a user", description = "Requires authority USER_RESET_PASSWORD. Enforces password policy and revokes all active refresh tokens.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Password reset successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "ERR_NOT_FOUND")
    })
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        userService.resetPassword(id, request, actor);
        return ResponseEntity.ok(ApiResponse.ok("Password reset successfully", null));
    }

    @GetMapping("/{id}/login-history")
    @PreAuthorize("hasAuthority('USER_READ')")
    @Operation(summary = "Get login history for a user", description = "Requires authority USER_READ.")
    public ResponseEntity<ApiResponse<PageResponse<LoginHistoryItem>>> getUserLoginHistory(
            @PathVariable Long id,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        userService.getUser(id);
        return ResponseEntity.ok(ApiResponse.ok(auditQueryService.getUserLoginHistory(id, pageable)));
    }
}
