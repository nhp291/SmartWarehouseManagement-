package com.iscms.backend.security.auth.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.exception.AppException;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ErrorCode;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.common.exception.UnauthorizedException;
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
import com.iscms.backend.security.auth.entity.PasswordResetToken;
import com.iscms.backend.security.auth.entity.RefreshToken;
import com.iscms.backend.security.auth.repository.PasswordResetTokenRepository;
import com.iscms.backend.security.auth.repository.RefreshTokenRepository;
import com.iscms.backend.security.jwt.JwtService;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TARGET_USER = "USER";
    private static final String TARGET_SESSION = "SESSION";
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(15);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginSecurityService loginSecurityService;
    private final PasswordResetMailService passwordResetMailService;
    private final ApplicationEventPublisher eventPublisher;
    private final Environment environment;

    @Override
    @Transactional
    public AuthTokenResponse login(LoginRequest request, String ipAddress, String userAgent) {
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

        saveRefreshToken(user.getId(), refreshToken, UUID.randomUUID().toString(), now, ipAddress, userAgent);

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
    public AuthTokenResponse refresh(RefreshTokenRequest request, String ipAddress, String userAgent) {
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
        String newHash = saveRefreshToken(user.getId(), newRefreshToken, existing.getFamilyId(), now, ipAddress, userAgent);

        existing.setRevoked(true);
        existing.setRevokedAt(now);
        existing.setLastUsedAt(now);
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
    @Transactional
    public void logoutAll(UserPrincipal principal, String ipAddress) {
        int count = refreshTokenRepository.revokeAllActiveByUserId(principal.getId(), Instant.now());
        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.LOGOUT_ALL, principal.getId(), principal.getUsername(), TARGET_USER,
                String.valueOf(principal.getId()), "SUCCESS", "Revoked " + count + " active session(s)", ipAddress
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
    public CurrentUserResponse updateProfile(UpdateProfileRequest request, UserPrincipal principal, String ipAddress) {
        User user = userRepository.findWithRolesById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        String newEmail = request.email().trim();
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(newEmail, user.getId())) {
            throw new ConflictException("Email '" + newEmail + "' is already in use");
        }

        String oldSnapshot = user.getEmail() + "|" + user.getFullName() + "|" + user.getPhone();
        user.setEmail(newEmail);
        user.setFullName(request.fullName().trim());
        user.setPhone(StringUtils.hasText(request.phone()) ? request.phone().trim() : null);

        User saved = userRepository.save(user);
        String newSnapshot = saved.getEmail() + "|" + saved.getFullName() + "|" + saved.getPhone();
        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.PROFILE_UPDATE, "AUTH", saved.getId(), saved.getUsername(),
                TARGET_USER, String.valueOf(saved.getId()), "SUCCESS",
                "User updated own profile", oldSnapshot, newSnapshot, ipAddress
        ));
        return toCurrentUserResponse(UserPrincipal.from(saved));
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

    @Override
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request, String ipAddress) {
        String genericMessage = "Nếu email tồn tại và đang hoạt động, mã xác nhận 6 chữ số đã được gửi tới hộp thư của bạn.";
        String email = request.email().trim();
        Instant now = Instant.now();

        User user = userRepository.findByUsernameOrEmailWithAuthorities(email).orElse(null);
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            return new ForgotPasswordResponse(genericMessage, null);
        }

        passwordResetTokenRepository.invalidateUnusedByUserId(user.getId(), now);

        String rawResetCode = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));

        PasswordResetToken resetEntity = new PasswordResetToken();
        resetEntity.setUserId(user.getId());
        resetEntity.setTokenHash(jwtService.sha256Hex(rawResetCode));
        resetEntity.setExpiresAt(now.plus(RESET_TOKEN_TTL));
        resetEntity.setUsed(false);
        passwordResetTokenRepository.save(resetEntity);

        boolean emailSent = passwordResetMailService.sendResetOtp(user.getEmail(), user.getFullName(), rawResetCode);

        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.PASSWORD_RESET_REQUEST, user.getId(), user.getUsername(), TARGET_USER,
                String.valueOf(user.getId()), "SUCCESS",
                emailSent ? "Password reset OTP emailed to user" : "Password reset OTP generated (SMTP not configured)",
                ipAddress
        ));

        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isTest = activeProfiles.contains("test");
        boolean isDevWithoutMail = activeProfiles.contains("dev") && !emailSent;
        return new ForgotPasswordResponse(genericMessage, (isTest || isDevWithoutMail) ? rawResetCode : null);
    }

    @Override
    @Transactional(readOnly = true)
    public void verifyResetToken(VerifyResetTokenRequest request) {
        String tokenHash = jwtService.sha256Hex(request.token().trim());
        Instant now = Instant.now();

        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Mã xác nhận không đúng hoặc đã hết hạn"));

        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(now)) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Mã xác nhận không đúng hoặc đã hết hạn");
        }

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getStatus() == UserStatus.INACTIVE || user.getStatus() == UserStatus.LOCKED) {
            throw new AppException(ErrorCode.ACCOUNT_LOCKED, ErrorCode.ACCOUNT_LOCKED.getDefaultMessage());
        }
    }

    @Override
    @Transactional
    public void resetPassword(ConfirmResetPasswordRequest request, String ipAddress) {
        String tokenHash = jwtService.sha256Hex(request.token().trim());
        Instant now = Instant.now();

        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Password reset token is invalid or expired"));

        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(now)) {
            throw new UnauthorizedException(ErrorCode.TOKEN_INVALID, "Password reset token is invalid or expired");
        }

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getStatus() == UserStatus.INACTIVE || user.getStatus() == UserStatus.LOCKED) {
            throw new AppException(ErrorCode.ACCOUNT_LOCKED, ErrorCode.ACCOUNT_LOCKED.getDefaultMessage());
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setStatus(UserStatus.ACTIVE);
        user.setFailedLoginAttempts(0);
        user.setLastFailedLoginAt(null);
        user.setLockedUntil(null);
        userRepository.save(user);

        resetToken.setUsed(true);
        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);

        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);

        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.PASSWORD_RESET_CONFIRM, user.getId(), user.getUsername(), TARGET_USER,
                String.valueOf(user.getId()), "SUCCESS", "Password reset completed via token", ipAddress
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionResponse> listActiveSessions(UserPrincipal principal) {
        return refreshTokenRepository
                .findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(principal.getId(), Instant.now())
                .stream()
                .map(rt -> new SessionResponse(
                        rt.getId(),
                        rt.getFamilyId(),
                        rt.getIpAddress(),
                        rt.getUserAgent(),
                        rt.getCreatedAt(),
                        rt.getLastUsedAt(),
                        rt.getExpiresAt()
                ))
                .toList();
    }

    @Override
    @Transactional
    public void revokeSession(Long sessionId, UserPrincipal principal, String ipAddress) {
        RefreshToken token = refreshTokenRepository.findByIdAndUserId(sessionId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Active session not found with id: " + sessionId));
        if (!token.isRevoked()) {
            token.setRevoked(true);
            token.setRevokedAt(Instant.now());
            refreshTokenRepository.save(token);
        }
        eventPublisher.publishEvent(new AuditEvent(
                AuditEventType.SESSION_REVOKE, principal.getId(), principal.getUsername(), TARGET_SESSION,
                String.valueOf(sessionId), "SUCCESS", "User revoked session " + sessionId, ipAddress
        ));
    }

    private String saveRefreshToken(
            Long userId,
            String rawToken,
            String familyId,
            Instant now,
            String ipAddress,
            String userAgent
    ) {
        String tokenHash = jwtService.sha256Hex(rawToken);
        RefreshToken entity = new RefreshToken();
        entity.setUserId(userId);
        entity.setTokenHash(tokenHash);
        entity.setFamilyId(familyId);
        entity.setExpiresAt(jwtService.calculateRefreshExpiry(now));
        entity.setRevoked(false);
        entity.setIpAddress(ipAddress);
        entity.setUserAgent(truncate(userAgent, 255));
        entity.setLastUsedAt(now);
        refreshTokenRepository.save(entity);
        return tokenHash;
    }

    private String truncate(String val, int max) {
        if (val == null || val.length() <= max) {
            return val;
        }
        return val.substring(0, max);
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
