package com.iscms.backend.warehouse.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.entity.Warehouse;
import com.iscms.backend.warehouse.entity.WarehouseLocation;
import com.iscms.backend.warehouse.entity.WarehouseStatus;
import com.iscms.backend.warehouse.repository.UserWarehouseRepository;
import com.iscms.backend.warehouse.repository.WarehouseLocationRepository;
import com.iscms.backend.warehouse.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WarehouseQueryAndScopeServiceImpl implements WarehouseQueryService, WarehouseScopeService {

    private static final Set<String> GLOBAL_ROLES = Set.of("ADMIN", "MANAGER");

    private final WarehouseRepository warehouseRepository;
    private final WarehouseLocationRepository locationRepository;
    private final UserWarehouseRepository userWarehouseRepository;

    @Override
    @Transactional(readOnly = true)
    public WarehouseSummary getActiveWarehouse(Long warehouseId) {
        WarehouseSummary summary = getWarehouse(warehouseId);
        if (summary.status() != WarehouseStatus.ACTIVE) {
            throw new BusinessException("Warehouse '" + summary.code() + "' is not ACTIVE");
        }
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public WarehouseSummary getWarehouse(Long warehouseId) {
        Warehouse w = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + warehouseId));
        return new WarehouseSummary(w.getId(), w.getCode(), w.getName(), w.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, WarehouseSummary> getWarehousesByIds(Collection<Long> warehouseIds) {
        if (warehouseIds == null || warehouseIds.isEmpty()) {
            return Map.of();
        }
        return warehouseRepository.findAllById(warehouseIds).stream()
                .collect(Collectors.toMap(
                        Warehouse::getId,
                        w -> new WarehouseSummary(w.getId(), w.getCode(), w.getName(), w.getStatus())
                ));
    }

    @Override
    @Transactional(readOnly = true)
    public LocationSummary getActiveLocation(Long warehouseId, Long locationId) {
        WarehouseLocation loc = locationRepository.findByIdAndWarehouseId(locationId, warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Location " + locationId + " not found in warehouse " + warehouseId
                ));
        if (loc.getStatus() != WarehouseStatus.ACTIVE) {
            throw new BusinessException("Location '" + loc.getCode() + "' is not ACTIVE");
        }
        return new LocationSummary(loc.getId(), loc.getWarehouseId(), loc.getCode(), loc.getName(), loc.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveWarehouses() {
        return warehouseRepository.count((root, q, cb) -> cb.equal(root.get("status"), WarehouseStatus.ACTIVE));
    }

    @Override
    @Transactional(readOnly = true)
    public void assertCanAccessWarehouse(UserPrincipal principal, Long warehouseId) {
        if (principal == null || warehouseId == null || isGlobalScopeUser(principal)) {
            return;
        }
        List<Long> assigned = userWarehouseRepository.findWarehouseIdsByUserId(principal.getId());
        if (!assigned.isEmpty() && !assigned.contains(warehouseId)) {
            throw new ForbiddenException("You do not have access scope for warehouse " + warehouseId);
        }
    }

    @Override
    public boolean isGlobalScopeUser(UserPrincipal principal) {
        return principal != null && principal.getRoleCodes().stream().anyMatch(GLOBAL_ROLES::contains);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getRestrictedWarehouseIds(UserPrincipal principal) {
        if (principal == null || isGlobalScopeUser(principal)) {
            return List.of();
        }
        return userWarehouseRepository.findWarehouseIdsByUserId(principal.getId());
    }
}
