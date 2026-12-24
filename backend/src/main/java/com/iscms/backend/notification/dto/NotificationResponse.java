package com.iscms.backend.notification.dto;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        String title,
        String message,
        String module,
        String referenceType,
        Long referenceId,
        boolean read,
        Instant readAt,
        Instant createdAt
) {}
