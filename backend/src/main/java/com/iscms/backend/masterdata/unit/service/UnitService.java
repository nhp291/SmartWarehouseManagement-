package com.iscms.backend.masterdata.unit.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.masterdata.product.repository.ProductRepository;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.masterdata.unit.dto.UnitResponse;
import com.iscms.backend.masterdata.unit.dto.UpdateUnitRequest;
import com.iscms.backend.masterdata.unit.entity.Unit;
import com.iscms.backend.masterdata.unit.mapper.UnitMapper;
import com.iscms.backend.masterdata.unit.repository.UnitRepository;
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
public class UnitService {

    private final UnitRepository unitRepository;
    private final ProductRepository productRepository;
    private final UnitMapper unitMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<UnitResponse> list(String keyword, Pageable pageable) {
        Specification<Unit> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), p),
                        cb.like(cb.lower(root.get("name")), p)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<UnitResponse> page = unitRepository.findAll(spec, pageable).map(unitMapper::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public UnitResponse get(Long id) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found with id: " + id));
        return unitMapper.toResponse(unit);
    }

    @Transactional
    public UnitResponse create(CreateUnitRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (unitRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Unit code '" + code + "' already exists");
        }
        Unit unit = new Unit();
        unit.setCode(code);
        unit.setName(request.name().trim());
        unit.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        Unit saved = unitRepository.save(unit);

        publishAudit(AuditEventType.UNIT_CREATE, saved.getId(), "Created unit '" + saved.getCode() + "'");
        return unitMapper.toResponse(saved);
    }

    @Transactional
    public UnitResponse update(Long id, UpdateUnitRequest request) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found with id: " + id));
        unit.setName(request.name().trim());
        unit.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        Unit saved = unitRepository.save(unit);

        publishAudit(AuditEventType.UNIT_UPDATE, saved.getId(), "Updated unit '" + saved.getCode() + "'");
        return unitMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Unit not found with id: " + id));
        if (productRepository.existsByUnitId(id)) {
            throw new ConflictException("Unit '" + unit.getCode() + "' is referenced by existing products");
        }
        unitRepository.delete(unit);
        publishAudit(AuditEventType.UNIT_DELETE, id, "Deleted unit '" + unit.getCode() + "'");
    }

    private void publishAudit(AuditEventType type, Long id, String detail) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "system";
        eventPublisher.publishEvent(AuditEvent.success(type, null, username, "UNIT", String.valueOf(id), detail));
    }
}
