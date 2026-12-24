package com.iscms.backend.common.event;

import java.util.Set;

public record WorkflowNotificationEvent(
        String title,
        String message,
        String module,
        String referenceType,
        Long referenceId,
        Set<String> targetRoleCodes,
        Long targetUserId
) {
    public static WorkflowNotificationEvent toRoles(
            String title,
            String message,
            String module,
            String referenceType,
            Long referenceId,
            Set<String> roles
    ) {
        return new WorkflowNotificationEvent(title, message, module, referenceType, referenceId, roles, null);
    }
}
