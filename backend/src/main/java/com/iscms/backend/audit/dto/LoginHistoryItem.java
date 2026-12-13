package com.iscms.backend.audit.dto;

import java.time.Instant;

public record LoginHistoryItem(
        Long id,
        String eventType,
        String status,
        String detail,
        String ipAddress,
        String traceId,
        Instant createdAt
) {}
