package com.iscms.backend.audit.service;

import com.iscms.backend.audit.dto.LoginHistoryItem;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.audit.repository.AuditLogRepository;
import com.iscms.backend.common.api.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditQueryServiceImpl implements AuditQueryService {

    private static final List<String> LOGIN_EVENTS = List.of(
            AuditEventType.LOGIN_SUCCESS.name(),
            AuditEventType.LOGIN_FAILURE.name()
    );

    private final AuditLogRepository auditLogRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LoginHistoryItem> getUserLoginHistory(Long userId, Pageable pageable) {
        Page<LoginHistoryItem> page = auditLogRepository
                .findByActorUserIdAndEventTypeInOrderByCreatedAtDesc(userId, LOGIN_EVENTS, pageable)
                .map(log -> new LoginHistoryItem(
                        log.getId(),
                        log.getEventType(),
                        log.getStatus(),
                        log.getDetail(),
                        log.getIpAddress(),
                        log.getTraceId(),
                        log.getCreatedAt()
                ));
        return PageResponse.from(page);
    }
}
