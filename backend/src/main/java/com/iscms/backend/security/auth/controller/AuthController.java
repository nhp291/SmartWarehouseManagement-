package com.iscms.backend.security.auth.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.security.auth.dto.AuthTokenResponse;
import com.iscms.backend.security.auth.dto.ChangePasswordRequest;
import com.iscms.backend.security.auth.dto.CurrentUserResponse;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.LogoutRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;
import com.iscms.backend.security.auth.service.AuthService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "JWT authentication, token rotation, and account session operations")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Login with username or email", description = "Public endpoint. Returns JWT access token (15m) and rotating refresh token (7d). Locks account for 15 minutes after 5 consecutive failures.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Authenticated successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION - Missing required fields"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_INVALID_CREDENTIALS - Invalid credentials"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "423", description = "ERR_ACCOUNT_LOCKED - Account is locked or disabled")
    })
    public ResponseEntity<ApiResponse<AuthTokenResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokenResponse response = authService.login(request, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Authenticated successfully", response));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Refresh access token", description = "Public endpoint. Rotates refresh token and revokes the previous token. Reusing a revoked token revokes all active sessions for that user.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Token refreshed successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION - Missing refreshToken"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_TOKEN_INVALID or ERR_TOKEN_REUSE")
    })
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        AuthTokenResponse response = authService.refresh(request);
        return ResponseEntity.ok(ApiResponse.ok("Token refreshed successfully", response));
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Logout current session", description = "Requires Bearer JWT. Revokes the provided refresh token.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Logged out successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ERR_FORBIDDEN - Token belongs to another user")
    })
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody LogoutRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        authService.logout(request, principal, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully", null));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current authenticated user profile", description = "Requires Bearer JWT. Returns profile, assigned roles, and effective permissions.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Profile retrieved"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED")
    })
    public ResponseEntity<ApiResponse<CurrentUserResponse>> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(authService.me(principal)));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Change own password", description = "Requires Bearer JWT. Validates current password and password policy, then revokes all active refresh tokens.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Password changed successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION - Password policy not satisfied"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_UNAUTHORIZED"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "ERR_BUSINESS_RULE - Current password incorrect")
    })
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        authService.changePassword(request, principal, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully", null));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
