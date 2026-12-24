package com.iscms.backend.audit.controller;

import com.iscms.backend.audit.dto.AuditLogResponse;
import com.iscms.backend.audit.service.AuditQueryService;
import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Audit Log", description = "Immutable audit trail query API (ADMIN: full access; MANAGER: operational scope)")
public class AuditLogController {

    private final AuditQueryService auditQueryService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('AUDIT_READ', 'AUDIT_READ_SCOPED')")
    @Operation(summary = "Search and filter immutable audit logs")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> list(
            @RequestParam(required = false) Long actorUserId,
            @RequestParam(required = false) String actorUsername,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Instant fromDate,
            @RequestParam(required = false) Instant toDate,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        boolean fullScope = actor.getPermissionCodes().contains("AUDIT_READ");
        return ResponseEntity.ok(ApiResponse.ok(auditQueryService.searchAuditLogs(
                actorUserId, actorUsername, eventType, module, status, keyword, fromDate, toDate, fullScope, pageable
        )));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('AUDIT_READ', 'AUDIT_READ_SCOPED')")
    @Operation(summary = "Get audit log details by ID")
    public ResponseEntity<ApiResponse<AuditLogResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        boolean fullScope = actor.getPermissionCodes().contains("AUDIT_READ");
        return ResponseEntity.ok(ApiResponse.ok(auditQueryService.getAuditLog(id, fullScope)));
    }
}
