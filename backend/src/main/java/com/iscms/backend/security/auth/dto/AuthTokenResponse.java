package com.iscms.backend.security.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AuthTokenResponse(
        @Schema(example = "Bearer")
        String tokenType,
        @Schema(example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,
        @Schema(example = "900")
        long expiresInSeconds,
        @Schema(example = "eyJhbGciOiJIUzI1NiJ9...")
        String refreshToken,
        CurrentUserResponse user
) {}
