package com.iscms.backend.audit.service;

import com.iscms.backend.audit.dto.AuditLogResponse;
import com.iscms.backend.audit.dto.LoginHistoryItem;
import com.iscms.backend.common.api.PageResponse;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

public interface AuditQueryService {

    PageResponse<LoginHistoryItem> getUserLoginHistory(Long userId, Pageable pageable);

    PageResponse<AuditLogResponse> searchAuditLogs(
            Long actorUserId,
            String actorUsername,
            String eventType,
            String module,
            String status,
            String keyword,
            Instant fromDate,
            Instant toDate,
            boolean fullScope,
            Pageable pageable
    );

    AuditLogResponse getAuditLog(Long id, boolean fullScope);
}
