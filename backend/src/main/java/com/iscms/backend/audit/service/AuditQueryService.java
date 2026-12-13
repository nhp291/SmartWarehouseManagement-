package com.iscms.backend.audit.service;

import com.iscms.backend.audit.dto.LoginHistoryItem;
import com.iscms.backend.common.api.PageResponse;
import org.springframework.data.domain.Pageable;

public interface AuditQueryService {

    PageResponse<LoginHistoryItem> getUserLoginHistory(Long userId, Pageable pageable);
}
