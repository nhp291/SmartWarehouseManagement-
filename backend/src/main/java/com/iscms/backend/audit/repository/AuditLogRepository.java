package com.iscms.backend.audit.repository;

import com.iscms.backend.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    Page<AuditLog> findByActorUserIdAndEventTypeInOrderByCreatedAtDesc(
            Long actorUserId,
            Collection<String> eventTypes,
            Pageable pageable
    );
}
