package com.iscms.backend.security.auth.controller;

import com.iscms.backend.audit.dto.LoginHistoryItem;
import com.iscms.backend.audit.service.AuditQueryService;
import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.security.auth.dto.AuthTokenResponse;
import com.iscms.backend.security.auth.dto.ChangePasswordRequest;
import com.iscms.backend.security.auth.dto.ConfirmResetPasswordRequest;
import com.iscms.backend.security.auth.dto.CurrentUserResponse;
import com.iscms.backend.security.auth.dto.ForgotPasswordRequest;
import com.iscms.backend.security.auth.dto.ForgotPasswordResponse;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.LogoutRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;
import com.iscms.backend.security.auth.dto.SessionResponse;
import com.iscms.backend.security.auth.dto.UpdateProfileRequest;
import com.iscms.backend.security.auth.dto.VerifyResetTokenRequest;
import com.iscms.backend.security.auth.service.AuthService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "JWT authentication, password recovery, profile, and active session management")
public class AuthController {

    private final AuthService authService;
    private final AuditQueryService auditQueryService;

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Login with username or email", description = "Public endpoint. Returns JWT access token (15m) and rotating refresh token (7d).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Authenticated successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "ERR_VALIDATION"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "ERR_INVALID_CREDENTIALS"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "423", description = "ERR_ACCOUNT_LOCKED")
    })
    public ResponseEntity<ApiResponse<AuthTokenResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokenResponse response = authService.login(
                request,
                extractClientIp(httpRequest),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(ApiResponse.ok("Authenticated successfully", response));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Refresh access token", description = "Public endpoint. Rotates refresh token and detects token reuse.")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthTokenResponse response = authService.refresh(
                request,
                extractClientIp(httpRequest),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(ApiResponse.ok("Token refreshed successfully", response));
    }

    @PostMapping("/forgot-password")
    @SecurityRequirements
    @Operation(summary = "Request password reset OTP", description = "Public endpoint. Generates a 6-digit OTP (SHA-256 hashed, valid 15m) and emails it to the account email.")
    public ResponseEntity<ApiResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        ForgotPasswordResponse response = authService.forgotPassword(request, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok(response.message(), response));
    }

    @PostMapping("/verify-reset-token")
    @SecurityRequirements
    @Operation(summary = "Verify password reset OTP code", description = "Public endpoint. Verifies that the 6-digit reset code is valid and not expired before showing the new password form.")
    public ResponseEntity<ApiResponse<Void>> verifyResetToken(
            @Valid @RequestBody VerifyResetTokenRequest request
    ) {
        authService.verifyResetToken(request);
        return ResponseEntity.ok(ApiResponse.ok("Reset code verified successfully", null));
    }

    @PostMapping("/reset-password")
    @SecurityRequirements
    @Operation(summary = "Reset password using token", description = "Public endpoint. Validates reset token hash, updates password, and revokes active sessions.")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ConfirmResetPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.resetPassword(request, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Password has been reset successfully", null));
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Logout current session", description = "Requires Bearer JWT. Revokes the provided refresh token.")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody LogoutRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        authService.logout(request, principal, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully", null));
    }

    @PostMapping("/logout-all")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Logout all active sessions", description = "Requires Bearer JWT. Revokes all active refresh tokens of the authenticated user.")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        authService.logoutAll(principal, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("All active sessions revoked", null));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current authenticated user profile")
    public ResponseEntity<ApiResponse<CurrentUserResponse>> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.ok(authService.me(principal)));
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Update own profile", description = "Allows updating email, fullName, and phone only; cannot modify roles or status.")
    public ResponseEntity<ApiResponse<CurrentUserResponse>> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile updated successfully",
                authService.updateProfile(request, principal, extractClientIp(httpRequest))
        ));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Change own password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        authService.changePassword(request, principal, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully", null));
    }

    @GetMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "List active login sessions for current user")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> listSessions(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(authService.listActiveSessions(principal)));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Revoke a specific active session")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable Long sessionId,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        authService.revokeSession(sessionId, principal, extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Session revoked successfully", null));
    }

    @GetMapping("/login-history")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get login history for current user")
    public ResponseEntity<ApiResponse<PageResponse<LoginHistoryItem>>> ownLoginHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(auditQueryService.getUserLoginHistory(principal.getId(), pageable)));
    }

    private String extractClientIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            ip = forwarded.split(",")[0].trim();
        }
        if (ip != null && ip.length() > 64) {
            return ip.substring(0, 64);
        }
        return ip;
    }
}
