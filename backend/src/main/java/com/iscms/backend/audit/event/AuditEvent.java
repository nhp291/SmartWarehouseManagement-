package com.iscms.backend.audit.event;

public record AuditEvent(
        AuditEventType eventType,
        String module,
        Long actorUserId,
        String actorUsername,
        String targetType,
        String targetId,
        String status,
        String detail,
        String oldValue,
        String newValue,
        String ipAddress
) {
    public AuditEvent(
            AuditEventType eventType,
            Long actorUserId,
            String actorUsername,
            String targetType,
            String targetId,
            String status,
            String detail,
            String ipAddress
    ) {
        this(eventType, inferModule(eventType), actorUserId, actorUsername, targetType, targetId, status, detail, null, null, ipAddress);
    }

    public static AuditEvent success(
            AuditEventType eventType,
            Long actorUserId,
            String actorUsername,
            String targetType,
            String targetId,
            String detail
    ) {
        return new AuditEvent(eventType, inferModule(eventType), actorUserId, actorUsername, targetType, targetId, "SUCCESS", detail, null, null, null);
    }

    public static AuditEvent success(
            AuditEventType eventType,
            String module,
            Long actorUserId,
            String actorUsername,
            String targetType,
            String targetId,
            String detail,
            String oldValue,
            String newValue
    ) {
        return new AuditEvent(eventType, module, actorUserId, actorUsername, targetType, targetId, "SUCCESS", detail, oldValue, newValue, null);
    }

    public static AuditEvent failure(
            AuditEventType eventType,
            Long actorUserId,
            String actorUsername,
            String targetType,
            String targetId,
            String detail
    ) {
        return new AuditEvent(eventType, inferModule(eventType), actorUserId, actorUsername, targetType, targetId, "FAILURE", detail, null, null, null);
    }

    private static String inferModule(AuditEventType eventType) {
        if (eventType == null) {
            return "SYSTEM";
        }
        String name = eventType.name();
        if (name.startsWith("LOGIN") || name.startsWith("LOGOUT") || name.startsWith("SESSION")
                || name.startsWith("PASSWORD") || name.equals("PROFILE_UPDATE")) {
            return "AUTH";
        }
        if (name.startsWith("USER_")) {
            return "USER";
        }
        if (name.startsWith("ROLE_")) {
            return "RBAC";
        }
        if (name.startsWith("CATEGORY_") || name.startsWith("UNIT_")
                || name.startsWith("PRODUCT_") || name.startsWith("SUPPLIER_")
                || name.startsWith("CUSTOMER_")) {
            return "MASTER_DATA";
        }
        if (name.startsWith("WAREHOUSE_")) {
            return "WAREHOUSE";
        }
        if (name.startsWith("PO_") || name.startsWith("RECEIPT_")) {
            return "PURCHASE";
        }
        if (name.startsWith("SO_") || name.startsWith("ISSUE_")) {
            return "SALES";
        }
        if (name.startsWith("STOCKTAKE_") || name.startsWith("ADJUSTMENT_") || name.startsWith("TRANSFER_")) {
            return "INVENTORY";
        }
        if (name.startsWith("AI_")) {
            return "AI";
        }
        return "SYSTEM";
    }
}
