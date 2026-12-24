package com.iscms.backend.audit.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String eventType,
        String module,
        Long actorUserId,
        String actorUsername,
        String targetType,
        String targetId,
        String status,
        String detail,
        String oldValue,
        String newValue,
        String ipAddress,
        String traceId,
        Instant createdAt
) {}
