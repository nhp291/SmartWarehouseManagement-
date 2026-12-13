package com.iscms.backend.audit.service;

import com.iscms.backend.audit.dto.AuditLogResponse;
import com.iscms.backend.audit.dto.LoginHistoryItem;
import com.iscms.backend.audit.entity.AuditLog;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.audit.repository.AuditLogRepository;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuditQueryServiceImpl implements AuditQueryService {

    private static final List<String> LOGIN_EVENTS = List.of(
            AuditEventType.LOGIN_SUCCESS.name(),
            AuditEventType.LOGIN_FAILURE.name()
    );
    private static final Set<String> MANAGER_ALLOWED_MODULES = Set.of(
            "MASTER_DATA", "WAREHOUSE", "INVENTORY", "PURCHASE", "SALES", "AI"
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

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> searchAuditLogs(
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
    ) {
        if (!fullScope && StringUtils.hasText(module)
                && !MANAGER_ALLOWED_MODULES.contains(module.trim().toUpperCase(Locale.ROOT))) {
            throw new ForbiddenException("Your scope only permits viewing operational audit logs");
        }

        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!fullScope) {
                predicates.add(root.get("module").in(MANAGER_ALLOWED_MODULES));
            }
            if (actorUserId != null) {
                predicates.add(cb.equal(root.get("actorUserId"), actorUserId));
            }
            if (StringUtils.hasText(actorUsername)) {
                predicates.add(cb.like(cb.lower(root.get("actorUsername")),
                        "%" + actorUsername.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (StringUtils.hasText(eventType)) {
                predicates.add(cb.equal(root.get("eventType"), eventType.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(module)) {
                predicates.add(cb.equal(root.get("module"), module.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(status)) {
                predicates.add(cb.equal(root.get("status"), status.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("detail")), p),
                        cb.like(cb.lower(root.get("actorUsername")), p),
                        cb.like(cb.lower(root.get("targetId")), p)
                ));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return PageResponse.from(auditLogRepository.findAll(spec, pageable).map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogResponse getAuditLog(Long id, boolean fullScope) {
        AuditLog log = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log not found with id: " + id));
        if (!fullScope && (log.getModule() == null || !MANAGER_ALLOWED_MODULES.contains(log.getModule()))) {
            throw new ForbiddenException("Your scope only permits viewing operational audit logs");
        }
        return toResponse(log);
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getEventType(),
                log.getModule(),
                log.getActorUserId(),
                log.getActorUsername(),
                log.getTargetType(),
                log.getTargetId(),
                log.getStatus(),
                log.getDetail(),
                log.getOldValue(),
                log.getNewValue(),
                log.getIpAddress(),
                log.getTraceId(),
                log.getCreatedAt()
        );
    }
}
