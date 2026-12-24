package com.iscms.backend.inventory.service;

import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.inventory.dto.InventoryValuationResponse;
import com.iscms.backend.inventory.dto.StockAvailabilityResponse;
import com.iscms.backend.inventory.dto.StockBalanceResponse;
import com.iscms.backend.inventory.dto.StockMovementResponse;
import com.iscms.backend.inventory.dto.StockSummaryResponse;
import com.iscms.backend.inventory.entity.MovementType;
import com.iscms.backend.inventory.entity.StockBalance;
import com.iscms.backend.inventory.entity.StockMovement;
import com.iscms.backend.inventory.repository.StockBalanceRepository;
import com.iscms.backend.inventory.repository.StockMovementRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryQueryServiceImpl implements InventoryQueryService {

    private final StockBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<StockBalanceResponse> listBalances(
            String keyword,
            Long warehouseId,
            Long productId,
            Long locationId,
            boolean lowStockOnly,
            boolean outOfStockOnly,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<StockBalance> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (warehouseId != null) {
                predicates.add(cb.equal(root.get("warehouseId"), warehouseId));
            } else if (!restrictedWh.isEmpty()) {
                predicates.add(root.get("warehouseId").in(restrictedWh));
            }
            if (productId != null) {
                predicates.add(cb.equal(root.get("productId"), productId));
            }
            if (locationId != null) {
                predicates.add(cb.equal(root.get("locationId"), locationId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        List<StockBalance> allMatching = balanceRepository.findAll(spec);
        List<StockBalanceResponse> enriched = enrichBalances(allMatching).stream()
                .filter(b -> !StringUtils.hasText(keyword)
                        || b.productSku().toLowerCase(Locale.ROOT).contains(keyword.trim().toLowerCase(Locale.ROOT))
                        || b.productName().toLowerCase(Locale.ROOT).contains(keyword.trim().toLowerCase(Locale.ROOT)))
                .filter(b -> !lowStockOnly || b.lowStock())
                .filter(b -> !outOfStockOnly || b.outOfStock())
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), enriched.size());
        List<StockBalanceResponse> slice = start >= enriched.size() ? List.of() : enriched.subList(start, end);
        return PageResponse.from(new PageImpl<>(slice, pageable, enriched.size()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockSummaryResponse> listProductSummaries(
            String keyword,
            Long warehouseId,
            boolean lowStockOnly,
            boolean outOfStockOnly,
            UserPrincipal actor
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        List<StockBalance> balances = balanceRepository.findAll().stream()
                .filter(b -> warehouseId == null || b.getWarehouseId().equals(warehouseId))
                .filter(b -> restrictedWh.isEmpty() || restrictedWh.contains(b.getWarehouseId()))
                .toList();

        Set<Long> productIds = balances.stream().map(StockBalance::getProductId).collect(Collectors.toSet());
        Map<Long, MasterDataQueryService.ProductSummary> products = masterDataQueryService.getProductsByIds(productIds);

        Map<Long, List<StockBalance>> byProduct = balances.stream()
                .collect(Collectors.groupingBy(StockBalance::getProductId, LinkedHashMap::new, Collectors.toList()));

        List<StockSummaryResponse> summaries = new ArrayList<>();
        for (var entry : byProduct.entrySet()) {
            var prod = products.get(entry.getKey());
            if (prod == null) {
                continue;
            }
            if (StringUtils.hasText(keyword)) {
                String kw = keyword.trim().toLowerCase(Locale.ROOT);
                if (!prod.sku().toLowerCase(Locale.ROOT).contains(kw)
                        && !prod.name().toLowerCase(Locale.ROOT).contains(kw)) {
                    continue;
                }
            }
            BigDecimal onHand = entry.getValue().stream().map(StockBalance::getQuantityOnHand).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal reserved = entry.getValue().stream().map(StockBalance::getQuantityReserved).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal available = onHand.subtract(reserved);
            BigDecimal inTransit = entry.getValue().stream().map(StockBalance::getQuantityInTransit).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalValue = entry.getValue().stream()
                    .map(b -> b.getQuantityOnHand().multiply(b.getAverageUnitCost()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            boolean outOfStock = onHand.compareTo(BigDecimal.ZERO) <= 0;
            boolean lowStock = prod.minStockLevel().compareTo(BigDecimal.ZERO) > 0
                    && onHand.compareTo(prod.minStockLevel()) <= 0;

            if (lowStockOnly && !lowStock) {
                continue;
            }
            if (outOfStockOnly && !outOfStock) {
                continue;
            }

            summaries.add(new StockSummaryResponse(
                    prod.id(), prod.sku(), prod.name(), onHand, reserved, available, inTransit,
                    prod.minStockLevel(), totalValue, lowStock, outOfStock
            ));
        }
        return summaries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockBalanceResponse> getByProduct(Long productId, UserPrincipal actor) {
        masterDataQueryService.getProduct(productId);
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        List<StockBalance> rows = balanceRepository.findByProductId(productId).stream()
                .filter(b -> restrictedWh.isEmpty() || restrictedWh.contains(b.getWarehouseId()))
                .toList();
        return enrichBalances(rows);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockBalanceResponse> getByWarehouse(Long warehouseId, UserPrincipal actor) {
        warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        warehouseQueryService.getWarehouse(warehouseId);
        return enrichBalances(balanceRepository.findByWarehouseId(warehouseId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockBalanceResponse> listExpiringSoon(int days, UserPrincipal actor) {
        LocalDate cutoff = LocalDate.now().plusDays(Math.max(days, 0));
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        List<StockBalance> rows = balanceRepository
                .findByExpiryDateIsNotNullAndExpiryDateLessThanEqualAndQuantityOnHandGreaterThan(cutoff, BigDecimal.ZERO)
                .stream()
                .filter(b -> restrictedWh.isEmpty() || restrictedWh.contains(b.getWarehouseId()))
                .toList();
        return enrichBalances(rows);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryValuationResponse getValuation(Long warehouseId, UserPrincipal actor) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        List<StockBalance> rows = (warehouseId != null ? balanceRepository.findByWarehouseId(warehouseId) : balanceRepository.findAll())
                .stream()
                .filter(b -> restrictedWh.isEmpty() || restrictedWh.contains(b.getWarehouseId()))
                .toList();

        Set<Long> whIds = rows.stream().map(StockBalance::getWarehouseId).collect(Collectors.toSet());
        Map<Long, WarehouseQueryService.WarehouseSummary> whMap = warehouseQueryService.getWarehousesByIds(whIds);

        Map<Long, List<StockBalance>> byWh = rows.stream()
                .collect(Collectors.groupingBy(StockBalance::getWarehouseId, LinkedHashMap::new, Collectors.toList()));

        List<InventoryValuationResponse.WarehouseValuationItem> whItems = new ArrayList<>();
        BigDecimal grandTotal = BigDecimal.ZERO;
        for (var entry : byWh.entrySet()) {
            var wh = whMap.get(entry.getKey());
            BigDecimal qty = entry.getValue().stream().map(StockBalance::getQuantityOnHand).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal val = entry.getValue().stream()
                    .map(b -> b.getQuantityOnHand().multiply(b.getAverageUnitCost()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            grandTotal = grandTotal.add(val);
            whItems.add(new InventoryValuationResponse.WarehouseValuationItem(
                    entry.getKey(),
                    wh != null ? wh.code() : null,
                    wh != null ? wh.name() : null,
                    qty,
                    val
            ));
        }

        long skusInStock = rows.stream()
                .filter(b -> b.getQuantityOnHand().compareTo(BigDecimal.ZERO) > 0)
                .map(StockBalance::getProductId)
                .distinct()
                .count();
        return new InventoryValuationResponse(grandTotal, skusInStock, whItems);
    }

    @Override
    @Transactional(readOnly = true)
    public StockAvailabilityResponse getAvailability(Long productId, Long warehouseId, UserPrincipal actor) {
        warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        List<StockBalance> rows = balanceRepository.findByProductId(productId).stream()
                .filter(b -> b.getWarehouseId().equals(warehouseId))
                .toList();
        BigDecimal onHand = rows.stream().map(StockBalance::getQuantityOnHand).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reserved = rows.stream().map(StockBalance::getQuantityReserved).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal inTransit = rows.stream().map(StockBalance::getQuantityInTransit).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new StockAvailabilityResponse(productId, warehouseId, onHand, reserved, onHand.subtract(reserved), inTransit);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getOnHandForWarehouseProduct(Long productId, Long warehouseId) {
        return balanceRepository.findByProductId(productId).stream()
                .filter(b -> b.getWarehouseId().equals(warehouseId))
                .map(StockBalance::getQuantityOnHand)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<StockMovementResponse> listMovements(
            Long productId,
            Long warehouseId,
            MovementType movementType,
            String referenceType,
            Instant fromDate,
            Instant toDate,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<StockMovement> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (productId != null) {
                predicates.add(cb.equal(root.get("productId"), productId));
            }
            if (warehouseId != null) {
                predicates.add(cb.equal(root.get("warehouseId"), warehouseId));
            } else if (!restrictedWh.isEmpty()) {
                predicates.add(root.get("warehouseId").in(restrictedWh));
            }
            if (movementType != null) {
                predicates.add(cb.equal(root.get("movementType"), movementType));
            }
            if (StringUtils.hasText(referenceType)) {
                predicates.add(cb.equal(root.get("referenceType"), referenceType.trim().toUpperCase(Locale.ROOT)));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("movementAt"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("movementAt"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<StockMovement> page = movementRepository.findAll(spec, pageable);
        Set<Long> prodIds = page.getContent().stream().map(StockMovement::getProductId).collect(Collectors.toSet());
        Set<Long> whIds = page.getContent().stream().map(StockMovement::getWarehouseId).collect(Collectors.toSet());
        var prods = masterDataQueryService.getProductsByIds(prodIds);
        var whs = warehouseQueryService.getWarehousesByIds(whIds);

        Page<StockMovementResponse> mapped = page.map(m -> {
            var p = prods.get(m.getProductId());
            var w = whs.get(m.getWarehouseId());
            return new StockMovementResponse(
                    m.getId(),
                    m.getMovementCode(),
                    m.getProductId(),
                    p != null ? p.sku() : null,
                    p != null ? p.name() : null,
                    m.getWarehouseId(),
                    w != null ? w.code() : null,
                    m.getLocationId(),
                    m.getMovementType(),
                    m.getReferenceType(),
                    m.getReferenceId(),
                    m.getReferenceCode(),
                    m.getLotNumber(),
                    m.getExpiryDate(),
                    m.getQuantityDelta(),
                    m.getUnitCost(),
                    m.getBalanceBefore(),
                    m.getBalanceAfter(),
                    m.getReason(),
                    m.getPerformedBy(),
                    m.getMovementAt()
            );
        });
        return PageResponse.from(mapped);
    }

    private List<StockBalanceResponse> enrichBalances(List<StockBalance> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> prodIds = rows.stream().map(StockBalance::getProductId).collect(Collectors.toSet());
        Set<Long> whIds = rows.stream().map(StockBalance::getWarehouseId).collect(Collectors.toSet());
        var prods = masterDataQueryService.getProductsByIds(prodIds);
        var whs = warehouseQueryService.getWarehousesByIds(whIds);

        return rows.stream().map(b -> {
            var p = prods.get(b.getProductId());
            var w = whs.get(b.getWarehouseId());
            BigDecimal minLevel = p != null ? p.minStockLevel() : BigDecimal.ZERO;
            boolean outOfStock = b.getQuantityOnHand().compareTo(BigDecimal.ZERO) <= 0;
            boolean lowStock = minLevel.compareTo(BigDecimal.ZERO) > 0
                    && b.getQuantityOnHand().compareTo(minLevel) <= 0;
            return new StockBalanceResponse(
                    b.getId(),
                    b.getProductId(),
                    p != null ? p.sku() : null,
                    p != null ? p.name() : null,
                    b.getWarehouseId(),
                    w != null ? w.code() : null,
                    w != null ? w.name() : null,
                    b.getLocationId(),
                    b.getLotNumber(),
                    b.getExpiryDate(),
                    b.getQuantityOnHand(),
                    b.getQuantityReserved(),
                    b.getQuantityAvailable(),
                    b.getQuantityInTransit(),
                    b.getAverageUnitCost(),
                    minLevel,
                    lowStock,
                    outOfStock,
                    b.getLastMovementAt()
            );
        }).toList();
    }
}
