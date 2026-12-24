package com.iscms.backend.security.auth.service;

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

import java.util.List;

public interface AuthService {

    AuthTokenResponse login(LoginRequest request, String ipAddress, String userAgent);

    AuthTokenResponse refresh(RefreshTokenRequest request, String ipAddress, String userAgent);

    void logout(LogoutRequest request, UserPrincipal principal, String ipAddress);

    void logoutAll(UserPrincipal principal, String ipAddress);

    CurrentUserResponse me(UserPrincipal principal);

    CurrentUserResponse updateProfile(UpdateProfileRequest request, UserPrincipal principal, String ipAddress);

    void changePassword(ChangePasswordRequest request, UserPrincipal principal, String ipAddress);

    ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request, String ipAddress);

    void verifyResetToken(VerifyResetTokenRequest request);

    void resetPassword(ConfirmResetPasswordRequest request, String ipAddress);

    List<SessionResponse> listActiveSessions(UserPrincipal principal);

    void revokeSession(Long sessionId, UserPrincipal principal, String ipAddress);
}
