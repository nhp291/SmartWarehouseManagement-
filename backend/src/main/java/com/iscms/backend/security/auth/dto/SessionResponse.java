package com.iscms.backend.security.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record SessionResponse(
        @Schema(example = "12")
        Long id,
        @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        String familyId,
        @Schema(example = "127.0.0.1")
        String ipAddress,
        @Schema(example = "Mozilla/5.0 ...")
        String userAgent,
        Instant createdAt,
        Instant lastUsedAt,
        Instant expiresAt
) {}
