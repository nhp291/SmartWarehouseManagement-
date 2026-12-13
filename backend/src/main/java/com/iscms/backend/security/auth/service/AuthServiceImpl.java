package com.iscms.backend.security.auth.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.exception.AppException;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ErrorCode;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.common.exception.UnauthorizedException;
import com.iscms.backend.security.auth.dto.AuthTokenResponse;
import com.iscms.backend.security.auth.dto.ChangePasswordRequest;
import com.iscms.backend.security.auth.dto.CurrentUserResponse;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.LogoutRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;
import com.iscms.backend.security.auth.entity.RefreshToken;
import com.iscms.backend.security.auth.repository.RefreshTokenRepository;
import com.iscms.backend.security.jwt.JwtService;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TARGET_USER = "USER";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginSecurityService loginSecurityService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public AuthTokenResponse login(LoginRequest request, String ipAddress) {
        String identifier = request.identifier().trim();
        Instant now = Instant.now();

        User user = userRepository.findByUsernameOrEmailWithAuthorities(identifier).orElse(null);
        if (user == null) {
            eventPublisher.publishEvent(new AuditEvent(
                    AuditEventType.LOGIN_FAILURE, null, identifier, TARGET_USER, null,
                    "FAILURE", "Invalid login attempt", ipAddress
            ));
            throw new UnauthorizedException(
                    ErrorCode.INVALID_CREDENTIALS,
                    ErrorCode.INVALID_CREDENTIALS.getDefaultMessage()
            );
        }

        boolean passwordMatches = passwordEncoder.matches(request.password(), user.getPasswordHash());
        if (!passwordMatches) {
            if (user.getStatus() == UserStatus.ACTIVE && !user.isTemporarilyLocked(now)) {
                loginSecurityService.recordFailedAttempt(user.getId(), now);
            }
            eventPublisher.publishEvent(new AuditEvent(
                    AuditEventType.LOGIN_FAILURE, user.getId(), user.getUsername(), TARGET_USER,
                    String.valueOf(user.getId()), "FAILURE", "Invalid credentials", ipAddress
            ));
            throw new UnauthorizedException(
                    ErrorCode.INVALID_CREDENTIALS,
                    ErrorCode.INVALID_CREDENTIALS.getDefaultMessage()
            );
        }

        if (user.getStatus() != UserStatus.ACTIVE || user.isTemporarilyLocked(now)) {
            eventPublisher.publishEvent(new AuditEvent(
                    AuditEventType.LOGIN_FAILURE, user.getId(), user.getUsername(), TARGET_USER,
                    String.valueOf(user.getId()), "FAILURE", "Account locked or inactive", ipAddress
            ));
            throw new AppException(
                    ErrorCode.ACCOUNT_LOCKED,
                    ErrorCode.ACCOUNT_LOCKED.getDefaultMessage()
            );
        }

        if (user.getFailedLoginAttempts() > 0 || user.getLockedUntil() != null || user.getLastFailedLoginAt() != null) {
            user.setFailedLoginAttempts(0);
            user.setLastFailedLoginAt(null);
            user.setLockedUntil(null);
            userRepository.save(user);
        }

        UserPrincipal principal = UserPrincipal.from(user);
        String accessToken = jwtService.generateAccessToken(principal);
        String refreshToken = jwtService.generateRefreshToken(user.getId(), user.getUsername());

        saveRefreshToken(user.getId(), refreshToken, UUID.randomUUID().toString(), now);

        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.LOGIN_SUCCESS, user.getId(), user.getUsername(), TARGET_USER,
                String.valueOf(user.getId()), "SUCCESS", "User authenticated", ipAddress
        ));

        return new AuthTokenResponse(
                "Bearer",
                accessToken,
                jwtService.getAccessExpirationSeconds(),
                refreshToken,
                toCurrentUserResponse(principal)
        );
    }

    @Override
    @Transactional
    public AuthTokenResponse refresh(RefreshTokenRequest request) {
        String rawToken = request.refreshToken().trim();
        jwtService.parseAndValidateRefreshToken(rawToken);
        String tokenHash = jwtService.sha256Hex(rawToken);
        Instant now = Instant.now();

        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Invalid refresh token"));

        if (existing.isRevoked()) {
            loginSecurityService.revokeAllUserTokens(existing.getUserId(), now);
            throw new UnauthorizedException(
                    ErrorCode.TOKEN_REUSE_DETECTED,
                    ErrorCode.TOKEN_REUSE_DETECTED.getDefaultMessage()
            );
        }

        if (existing.getExpiresAt().isBefore(now)) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Refresh token has expired");
        }

        User user = userRepository.findWithRolesById(existing.getUserId())
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "User no longer exists"));
        if (user.getStatus() != UserStatus.ACTIVE || user.isTemporarilyLocked(now)) {
            throw new AppException(ErrorCode.ACCOUNT_LOCKED, ErrorCode.ACCOUNT_LOCKED.getDefaultMessage());
        }

        UserPrincipal principal = UserPrincipal.from(user);
        String newAccessToken = jwtService.generateAccessToken(principal);
        String newRefreshToken = jwtService.generateRefreshToken(user.getId(), user.getUsername());
        String newHash = saveRefreshToken(user.getId(), newRefreshToken, existing.getFamilyId(), now);

        existing.setRevoked(true);
        existing.setRevokedAt(now);
        existing.setReplacedByTokenHash(newHash);
        refreshTokenRepository.save(existing);

        return new AuthTokenResponse(
                "Bearer",
                newAccessToken,
                jwtService.getAccessExpirationSeconds(),
                newRefreshToken,
                toCurrentUserResponse(principal)
        );
    }

    @Override
    @Transactional
    public void logout(LogoutRequest request, UserPrincipal principal, String ipAddress) {
        String tokenHash = jwtService.sha256Hex(request.refreshToken().trim());
        Instant now = Instant.now();

        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(rt -> {
            if (!rt.getUserId().equals(principal.getId())) {
                throw new ForbiddenException("Cannot revoke another user's refresh token");
            }
            if (!rt.isRevoked()) {
                rt.setRevoked(true);
                rt.setRevokedAt(now);
                refreshTokenRepository.save(rt);
            }
        });

        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.LOGOUT, principal.getId(), principal.getUsername(), TARGET_USER,
                String.valueOf(principal.getId()), "SUCCESS", "User logged out", ipAddress
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public CurrentUserResponse me(UserPrincipal principal) {
        User user = userRepository.findWithRolesById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        return toCurrentUserResponse(UserPrincipal.from(user));
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request, UserPrincipal principal, String ipAddress) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException("New password must be different from current password");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), Instant.now());

        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.PASSWORD_CHANGE, user.getId(), user.getUsername(), TARGET_USER,
                String.valueOf(user.getId()), "SUCCESS", "Password changed by user", ipAddress
        ));
    }

    private String saveRefreshToken(Long userId, String rawToken, String familyId, Instant now) {
        String tokenHash = jwtService.sha256Hex(rawToken);
        RefreshToken entity = new RefreshToken();
        entity.setUserId(userId);
        entity.setTokenHash(tokenHash);
        entity.setFamilyId(familyId);
        entity.setExpiresAt(jwtService.calculateRefreshExpiry(now));
        entity.setRevoked(false);
        refreshTokenRepository.save(entity);
        return tokenHash;
    }

    private CurrentUserResponse toCurrentUserResponse(UserPrincipal principal) {
        return new CurrentUserResponse(
                principal.getId(),
                principal.getUsername(),
                principal.getEmail(),
                principal.getFullName(),
                principal.getPhone(),
                principal.getStatus(),
                principal.getRoleCodes(),
                principal.getPermissionCodes()
        );
    }
}
