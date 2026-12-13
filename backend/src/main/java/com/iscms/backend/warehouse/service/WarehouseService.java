package com.iscms.backend.warehouse.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.user.service.UserLookupService;
import com.iscms.backend.warehouse.dto.AssignWarehouseUsersRequest;
import com.iscms.backend.warehouse.dto.CreateWarehouseLocationRequest;
import com.iscms.backend.warehouse.dto.CreateWarehouseRequest;
import com.iscms.backend.warehouse.dto.UpdateWarehouseLocationRequest;
import com.iscms.backend.warehouse.dto.UpdateWarehouseRequest;
import com.iscms.backend.warehouse.dto.UpdateWarehouseStatusRequest;
import com.iscms.backend.warehouse.dto.WarehouseLocationResponse;
import com.iscms.backend.warehouse.dto.WarehouseResponse;
import com.iscms.backend.warehouse.entity.UserWarehouse;
import com.iscms.backend.warehouse.entity.UserWarehouseId;
import com.iscms.backend.warehouse.entity.Warehouse;
import com.iscms.backend.warehouse.entity.WarehouseLocation;
import com.iscms.backend.warehouse.entity.WarehouseStatus;
import com.iscms.backend.warehouse.mapper.WarehouseMapper;
import com.iscms.backend.warehouse.repository.UserWarehouseRepository;
import com.iscms.backend.warehouse.repository.WarehouseLocationRepository;
import com.iscms.backend.warehouse.repository.WarehouseRepository;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final WarehouseLocationRepository locationRepository;
    private final UserWarehouseRepository userWarehouseRepository;
    private final UserLookupService userLookupService;
    private final WarehouseScopeService warehouseScopeService;
    private final WarehouseMapper warehouseMapper;
    private final List<WarehouseUsageChecker> usageCheckers;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<WarehouseResponse> list(
            String keyword,
            WarehouseStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        List<Long> restrictedIds = warehouseScopeService.getRestrictedWarehouseIds(actor);
        Specification<Warehouse> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String p = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), p),
                        cb.like(cb.lower(root.get("name")), p)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (!restrictedIds.isEmpty()) {
                predicates.add(root.get("id").in(restrictedIds));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<WarehouseResponse> page = warehouseRepository.findAll(spec, pageable).map(warehouseMapper::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public WarehouseResponse get(Long id, UserPrincipal actor) {
        warehouseScopeService.assertCanAccessWarehouse(actor, id);
        Warehouse w = warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + id));
        return warehouseMapper.toResponse(w);
    }

    @Transactional
    public WarehouseResponse create(CreateWarehouseRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (warehouseRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Warehouse code '" + code + "' already exists");
        }
        if (request.managerUserId() != null) {
            userLookupService.assertUserExists(request.managerUserId());
        }

        Warehouse w = new Warehouse();
        w.setCode(code);
        w.setName(request.name().trim());
        w.setAddress(StringUtils.hasText(request.address()) ? request.address().trim() : null);
        w.setManagerUserId(request.managerUserId());
        w.setStatus(WarehouseStatus.ACTIVE);

        Warehouse saved = warehouseRepository.save(w);
        publishAudit(AuditEventType.WAREHOUSE_CREATE, saved.getId(), "Created warehouse '" + saved.getCode() + "'");
        return warehouseMapper.toResponse(saved);
    }

    @Transactional
    public WarehouseResponse update(Long id, UpdateWarehouseRequest request) {
        Warehouse w = warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + id));
        if (request.managerUserId() != null) {
            userLookupService.assertUserExists(request.managerUserId());
        }
        w.setName(request.name().trim());
        w.setAddress(StringUtils.hasText(request.address()) ? request.address().trim() : null);
        w.setManagerUserId(request.managerUserId());
        Warehouse saved = warehouseRepository.save(w);

        publishAudit(AuditEventType.WAREHOUSE_UPDATE, saved.getId(), "Updated warehouse '" + saved.getCode() + "'");
        return warehouseMapper.toResponse(saved);
    }

    @Transactional
    public WarehouseResponse updateStatus(Long id, UpdateWarehouseStatusRequest request) {
        Warehouse w = warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + id));
        w.setStatus(request.status());
        Warehouse saved = warehouseRepository.save(w);

        publishAudit(AuditEventType.WAREHOUSE_STATUS_CHANGE, saved.getId(),
                "Changed warehouse '" + saved.getCode() + "' status to " + request.status());
        return warehouseMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Warehouse w = warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + id));
        if (locationRepository.existsByWarehouseId(id)) {
            throw new ConflictException("Warehouse '" + w.getCode() + "' has storage locations; remove locations first or deactivate");
        }
        if (usageCheckers.stream().anyMatch(c -> c.isWarehouseInUse(id))) {
            throw new ConflictException("Warehouse '" + w.getCode() + "' has active stock or open transactions");
        }
        warehouseRepository.delete(w);
        publishAudit(AuditEventType.WAREHOUSE_DELETE, id, "Deleted warehouse '" + w.getCode() + "'");
    }

    @Transactional(readOnly = true)
    public List<WarehouseLocationResponse> listLocations(Long warehouseId, UserPrincipal actor) {
        warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        if (!warehouseRepository.existsById(warehouseId)) {
            throw new ResourceNotFoundException("Warehouse not found with id: " + warehouseId);
        }
        return locationRepository.findByWarehouseIdOrderByCodeAsc(warehouseId).stream()
                .map(warehouseMapper::toLocationResponse)
                .toList();
    }

    @Transactional
    public WarehouseLocationResponse createLocation(Long warehouseId, CreateWarehouseLocationRequest request) {
        if (!warehouseRepository.existsById(warehouseId)) {
            throw new ResourceNotFoundException("Warehouse not found with id: " + warehouseId);
        }
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (locationRepository.existsByWarehouseIdAndCodeIgnoreCase(warehouseId, code)) {
            throw new ConflictException("Location code '" + code + "' already exists in warehouse " + warehouseId);
        }

        WarehouseLocation loc = new WarehouseLocation();
        loc.setWarehouseId(warehouseId);
        loc.setCode(code);
        loc.setName(request.name().trim());
        loc.setZone(trimToNull(request.zone()));
        loc.setAisle(trimToNull(request.aisle()));
        loc.setRack(trimToNull(request.rack()));
        loc.setBin(trimToNull(request.bin()));
        loc.setStatus(WarehouseStatus.ACTIVE);

        WarehouseLocation saved = locationRepository.save(loc);
        publishAudit(AuditEventType.WAREHOUSE_LOCATION_CREATE, saved.getId(),
                "Created location '" + saved.getCode() + "' in warehouse " + warehouseId);
        return warehouseMapper.toLocationResponse(saved);
    }

    @Transactional
    public WarehouseLocationResponse updateLocation(
            Long warehouseId,
            Long locationId,
            UpdateWarehouseLocationRequest request
    ) {
        WarehouseLocation loc = locationRepository.findByIdAndWarehouseId(locationId, warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Location " + locationId + " not found in warehouse " + warehouseId
                ));
        loc.setName(request.name().trim());
        loc.setZone(trimToNull(request.zone()));
        loc.setAisle(trimToNull(request.aisle()));
        loc.setRack(trimToNull(request.rack()));
        loc.setBin(trimToNull(request.bin()));
        loc.setStatus(request.status());
        WarehouseLocation saved = locationRepository.save(loc);

        publishAudit(AuditEventType.WAREHOUSE_LOCATION_UPDATE, saved.getId(),
                "Updated location '" + saved.getCode() + "' in warehouse " + warehouseId);
        return warehouseMapper.toLocationResponse(saved);
    }

    @Transactional
    public void deleteLocation(Long warehouseId, Long locationId) {
        WarehouseLocation loc = locationRepository.findByIdAndWarehouseId(locationId, warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Location " + locationId + " not found in warehouse " + warehouseId
                ));
        if (usageCheckers.stream().anyMatch(c -> c.isLocationInUse(locationId))) {
            throw new ConflictException("Location '" + loc.getCode() + "' has existing stock or transactions");
        }
        locationRepository.delete(loc);
        publishAudit(AuditEventType.WAREHOUSE_LOCATION_DELETE, locationId,
                "Deleted location '" + loc.getCode() + "' in warehouse " + warehouseId);
    }

    @Transactional(readOnly = true)
    public List<Long> listAssignedUsers(Long warehouseId) {
        if (!warehouseRepository.existsById(warehouseId)) {
            throw new ResourceNotFoundException("Warehouse not found with id: " + warehouseId);
        }
        return userWarehouseRepository.findUserIdsByWarehouseId(warehouseId);
    }

    @Transactional
    public List<Long> assignUsers(Long warehouseId, AssignWarehouseUsersRequest request) {
        if (!warehouseRepository.existsById(warehouseId)) {
            throw new ResourceNotFoundException("Warehouse not found with id: " + warehouseId);
        }
        userLookupService.assertUsersExist(request.userIds());

        userWarehouseRepository.deleteByIdWarehouseId(warehouseId);
        String actor = currentUsername();
        Instant now = Instant.now();
        List<UserWarehouse> assignments = request.userIds().stream()
                .map(uid -> {
                    UserWarehouse uw = new UserWarehouse();
                    uw.setId(new UserWarehouseId(uid, warehouseId));
                    uw.setCreatedAt(now);
                    uw.setCreatedBy(actor);
                    return uw;
                })
                .toList();
        userWarehouseRepository.saveAll(assignments);

        publishAudit(AuditEventType.WAREHOUSE_SCOPE_ASSIGN, warehouseId,
                "Assigned " + request.userIds().size() + " user(s) to warehouse " + warehouseId);
        return userWarehouseRepository.findUserIdsByWarehouseId(warehouseId);
    }

    private String trimToNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }

    private String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "system";
    }

    private void publishAudit(AuditEventType type, Long id, String detail) {
        eventPublisher.publishEvent(AuditEvent.success(type, null, currentUsername(), "WAREHOUSE", String.valueOf(id), detail));
    }
}
