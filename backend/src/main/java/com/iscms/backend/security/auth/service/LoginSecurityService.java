package com.iscms.backend.security.auth.service;

import com.iscms.backend.security.auth.repository.RefreshTokenRepository;
import com.iscms.backend.security.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class LoginSecurityService {

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration FAILED_WINDOW = Duration.ofMinutes(15);
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedAttempt(Long userId, Instant now) {
        userRepository.findById(userId).ifPresent(user -> {
            Instant lastFailed = user.getLastFailedLoginAt();
            boolean withinWindow = lastFailed != null && !lastFailed.plus(FAILED_WINDOW).isBefore(now);
            int attempts = withinWindow ? user.getFailedLoginAttempts() + 1 : 1;

            user.setFailedLoginAttempts(attempts);
            user.setLastFailedLoginAt(now);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(now.plus(LOCK_DURATION));
            }
            userRepository.save(user);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeAllUserTokens(Long userId, Instant now) {
        refreshTokenRepository.revokeAllActiveByUserId(userId, now);
    }
}
