package com.iscms.backend.masterdata.supplier.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.masterdata.common.RecordStatus;
import com.iscms.backend.masterdata.common.SupplierUsageChecker;
import com.iscms.backend.masterdata.product.dto.UpdateStatusRequest;
import com.iscms.backend.masterdata.supplier.dto.CreateSupplierRequest;
import com.iscms.backend.masterdata.supplier.dto.SupplierResponse;
import com.iscms.backend.masterdata.supplier.dto.UpdateSupplierRequest;
import com.iscms.backend.masterdata.supplier.entity.Supplier;
import com.iscms.backend.masterdata.supplier.mapper.SupplierMapper;
import com.iscms.backend.masterdata.supplier.repository.SupplierRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final SupplierMapper supplierMapper;
    private final List<SupplierUsageChecker> usageCheckers;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> list(String keyword, RecordStatus status, Pageable pageable) {
        Specification<Supplier> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), p),
                        cb.like(cb.lower(root.get("name")), p),
                        cb.like(cb.lower(root.get("email")), p)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<SupplierResponse> page = supplierRepository.findAll(spec, pageable).map(supplierMapper::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public SupplierResponse get(Long id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + id));
        return supplierMapper.toResponse(supplier);
    }

    @Transactional
    public SupplierResponse create(CreateSupplierRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (supplierRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Supplier code '" + code + "' already exists");
        }
        Supplier s = new Supplier();
        s.setCode(code);
        s.setName(request.name().trim());
        s.setContactName(trimToNull(request.contactName()));
        s.setPhone(trimToNull(request.phone()));
        s.setEmail(trimToNull(request.email()));
        s.setAddress(trimToNull(request.address()));
        s.setStatus(RecordStatus.ACTIVE);
        Supplier saved = supplierRepository.save(s);

        publishAudit(AuditEventType.SUPPLIER_CREATE, saved.getId(), "Created supplier '" + saved.getCode() + "'");
        return supplierMapper.toResponse(saved);
    }

    @Transactional
    public SupplierResponse update(Long id, UpdateSupplierRequest request) {
        Supplier s = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + id));
        s.setName(request.name().trim());
        s.setContactName(trimToNull(request.contactName()));
        s.setPhone(trimToNull(request.phone()));
        s.setEmail(trimToNull(request.email()));
        s.setAddress(trimToNull(request.address()));
        Supplier saved = supplierRepository.save(s);

        publishAudit(AuditEventType.SUPPLIER_UPDATE, saved.getId(), "Updated supplier '" + saved.getCode() + "'");
        return supplierMapper.toResponse(saved);
    }

    @Transactional
    public SupplierResponse updateStatus(Long id, UpdateStatusRequest request) {
        Supplier s = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + id));
        s.setStatus(request.status());
        Supplier saved = supplierRepository.save(s);
        publishAudit(AuditEventType.SUPPLIER_STATUS_CHANGE, saved.getId(),
                "Changed supplier '" + saved.getCode() + "' status to " + request.status());
        return supplierMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Supplier s = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + id));
        if (usageCheckers.stream().anyMatch(c -> c.isSupplierReferenced(id))) {
            throw new ConflictException("Supplier '" + s.getCode() + "' has purchase or receipt history; set status to INACTIVE instead");
        }
        supplierRepository.delete(s);
        publishAudit(AuditEventType.SUPPLIER_DELETE, id, "Deleted supplier '" + s.getCode() + "'");
    }

    private String trimToNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }

    private void publishAudit(AuditEventType type, Long id, String detail) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "system";
        eventPublisher.publishEvent(AuditEvent.success(type, null, username, "SUPPLIER", String.valueOf(id), detail));
    }
}
