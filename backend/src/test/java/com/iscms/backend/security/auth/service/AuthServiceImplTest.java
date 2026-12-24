package com.iscms.backend.security.auth.service;

import com.iscms.backend.common.config.AppProperties;
import com.iscms.backend.common.exception.AppException;
import com.iscms.backend.common.exception.ErrorCode;
import com.iscms.backend.common.exception.UnauthorizedException;
import com.iscms.backend.security.auth.dto.AuthTokenResponse;
import com.iscms.backend.security.auth.dto.LoginRequest;
import com.iscms.backend.security.auth.dto.RefreshTokenRequest;
import com.iscms.backend.security.auth.entity.RefreshToken;
import com.iscms.backend.security.auth.repository.PasswordResetTokenRepository;
import com.iscms.backend.security.auth.repository.RefreshTokenRepository;
import com.iscms.backend.security.jwt.JwtService;
import com.iscms.backend.security.rbac.entity.Permission;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private LoginSecurityService loginSecurityService;
    @Mock
    private PasswordResetMailService passwordResetMailService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(10);
        AppProperties props = new AppProperties(
                new AppProperties.JwtProperties("unit-test-secret-key-must-be-at-least-32-bytes-long", 900_000L, 604_800_000L),
                new AppProperties.BootstrapProperties(new AppProperties.AdminBootstrapProperties("admin", "admin@iscms.local", "Admin@123")),
                new AppProperties.AiServiceProperties("http://localhost:8000"),
                new AppProperties.CorsProperties(List.of("http://localhost:5173"))
        );
        jwtService = new JwtService(props);
        authService = new AuthServiceImpl(
                userRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                passwordEncoder,
                jwtService,
                loginSecurityService,
                passwordResetMailService,
                eventPublisher,
                new MockEnvironment().withProperty("spring.profiles.active", "test")
        );
    }

    @Test
    void loginSuccess_issuesAccessAndRefreshTokens() {
        User user = buildActiveUser("alice", "Alice@123");
        when(userRepository.findByUsernameOrEmailWithAuthorities("alice")).thenReturn(Optional.of(user));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthTokenResponse response = authService.login(new LoginRequest("alice", "Alice@123"), "127.0.0.1", "JUnit");

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().username()).isEqualTo("alice");
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void loginWrongPassword_recordsAttemptAndThrowsInvalidCredentials() {
        User user = buildActiveUser("alice", "Alice@123");
        when(userRepository.findByUsernameOrEmailWithAuthorities("alice")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "Wrong@123"), "127.0.0.1", "JUnit"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);

        verify(loginSecurityService).recordFailedAttempt(eq(1L), any(Instant.class));
    }

    @Test
    void loginLockedUserWithCorrectPassword_throwsAccountLocked() {
        User user = buildActiveUser("alice", "Alice@123");
        user.setLockedUntil(Instant.now().plusSeconds(300));
        when(userRepository.findByUsernameOrEmailWithAuthorities("alice")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "Alice@123"), "127.0.0.1", "JUnit"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_LOCKED);
    }

    @Test
    void refreshReuse_revokesAllUserTokens() {
        User user = buildActiveUser("alice", "Alice@123");
        String rawRefresh = jwtService.generateRefreshToken(user.getId(), user.getUsername());
        RefreshToken revokedToken = new RefreshToken();
        revokedToken.setUserId(user.getId());
        revokedToken.setTokenHash(jwtService.sha256Hex(rawRefresh));
        revokedToken.setFamilyId("fam-1");
        revokedToken.setExpiresAt(Instant.now().plusSeconds(3600));
        revokedToken.setRevoked(true);

        when(refreshTokenRepository.findByTokenHash(revokedToken.getTokenHash()))
                .thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(rawRefresh), "127.0.0.1", "JUnit"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_REUSE_DETECTED);

        verify(loginSecurityService).revokeAllUserTokens(eq(1L), any(Instant.class));
    }

    private User buildActiveUser(String username, String rawPassword) {
        Permission p = new Permission();
        p.setCode("USER_READ");
        Role r = new Role();
        r.setCode("ADMIN");
        r.setPermissions(Set.of(p));

        User u = new User();
        u.setId(1L);
        u.setUsername(username);
        u.setEmail(username + "@iscms.local");
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setFullName("Alice Tester");
        u.setStatus(UserStatus.ACTIVE);
        u.setRoles(Set.of(r));
        return u;
    }
}
