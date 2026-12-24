package com.iscms.backend.audit.listener;

import com.iscms.backend.audit.entity.AuditLog;
import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.repository.AuditLogRepository;
import com.iscms.backend.common.web.TraceIdFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class AuditEventListener {

    private final AuditLogRepository auditLogRepository;

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAuditEvent(AuditEvent event) { 
        AuditLog logEntry = AuditLog.builder()
                .eventType(event.eventType().name())
                .module(event.module())
                .actorUserId(event.actorUserId())
                .actorUsername(event.actorUsername())
                .targetType(event.targetType())
                .targetId(event.targetId())
                .status(event.status())
                .detail(truncate(event.detail(), 500))
                .oldValue(event.oldValue())
                .newValue(event.newValue())
                .ipAddress(event.ipAddress())
                .traceId(TraceIdFilter.currentTraceId())
                .createdAt(Instant.now())
                .build();
        auditLogRepository.save(logEntry);
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }
}
