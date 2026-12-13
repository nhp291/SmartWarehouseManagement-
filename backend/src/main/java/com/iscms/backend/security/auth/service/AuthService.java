package com.iscms.backend.security.auth.service;

import com.iscms.backend.security.auth.dto.AuthTokenResponse;
import com.iscms.backend.security.auth.dto.ChangePasswordRequest;
import com.iscms.backend.security.auth.dto.CurrentUserResponse;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.LogoutRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;

public interface AuthService {

    AuthTokenResponse login(LoginRequest request, String ipAddress);

    AuthTokenResponse refresh(RefreshTokenRequest request);

    void logout(LogoutRequest request, UserPrincipal principal, String ipAddress);

    CurrentUserResponse me(UserPrincipal principal);

    void changePassword(ChangePasswordRequest request, UserPrincipal principal, String ipAddress);
}
