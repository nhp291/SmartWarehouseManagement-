package com.iscms.backend.audit.event;

public record AuditEvent(
        AuditEventType eventType,
        Long actorUserId,
        String actorUsername,
        String targetType,
        String targetId,
        String status,
        String detail,
        String ipAddress
) {
    public static AuditEvent success(
            AuditEventType eventType,
            Long actorUserId,
            String actorUsername,
            String targetType,
            String targetId,
            String detail
    ) {
        return new AuditEvent(eventType, actorUserId, actorUsername, targetType, targetId, "SUCCESS", detail, null);
    }

    public static AuditEvent failure(
            AuditEventType eventType,
            Long actorUserId,
            String actorUsername,
            String targetType,
            String targetId,
            String detail
    ) {
        return new AuditEvent(eventType, actorUserId, actorUsername, targetType, targetId, "FAILURE", detail, null);
    }
}
