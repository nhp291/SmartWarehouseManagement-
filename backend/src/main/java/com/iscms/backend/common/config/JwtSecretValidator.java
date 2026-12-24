package com.iscms.backend.common.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class JwtSecretValidator {

    private static final int MIN_SECRET_BYTES = 32;

    private final AppProperties appProperties;

    @PostConstruct
    public void validateJwtSecret() {
        String secret = appProperties.jwt() != null ? appProperties.jwt().secret() : null;
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable must be configured before starting ISCMS Backend."
            );
        }
        int byteLength = secret.getBytes(StandardCharsets.UTF_8).length;
        if (byteLength < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 256 bits (32 bytes); current length is " + byteLength + " bytes."
            );
        }
    }
}
