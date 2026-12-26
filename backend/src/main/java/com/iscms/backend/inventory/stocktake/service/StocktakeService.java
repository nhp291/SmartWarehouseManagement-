package com.iscms.backend.inventory.stocktake.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.util.SearchCriteriaUtils;
import com.iscms.backend.common.event.WorkflowNotificationEvent;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.inventory.adjustment.dto.CreateAdjustmentRequest;
import com.iscms.backend.inventory.adjustment.dto.StockAdjustmentResponse;
import com.iscms.backend.inventory.adjustment.service.StockAdjustmentService;
import com.iscms.backend.inventory.service.InventoryQueryService;
import com.iscms.backend.inventory.stocktake.dto.CreateStocktakeRequest;
import com.iscms.backend.inventory.stocktake.dto.RecordStocktakeCountsRequest;
import com.iscms.backend.inventory.stocktake.dto.StocktakeResponse;
import com.iscms.backend.inventory.stocktake.entity.Stocktake;
import com.iscms.backend.inventory.stocktake.entity.StocktakeItem;
import com.iscms.backend.inventory.stocktake.entity.StocktakeStatus;
import com.iscms.backend.inventory.stocktake.repository.StocktakeRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StocktakeService {

    private final StocktakeRepository stocktakeRepository;
    private final InventoryQueryService inventoryQueryService;
    private final StockAdjustmentService adjustmentService;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<StocktakeResponse> list(
            String keyword,
            Long warehouseId,
            StocktakeStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<Stocktake> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("stocktakeNumber")));
            }
            if (warehouseId != null) {
                predicates.add(cb.equal(root.get("warehouseId"), warehouseId));
            } else if (!restrictedWh.isEmpty()) {
                predicates.add(root.get("warehouseId").in(restrictedWh));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Stocktake> page = stocktakeRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(st -> toResponse(stocktakeRepository.findWithItemsById(st.getId()).orElse(st))));
    }

    @Transactional(readOnly = true)
    public StocktakeResponse get(Long id, UserPrincipal actor) {
        Stocktake st = stocktakeRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stocktake not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, st.getWarehouseId());
        return toResponse(st);
    }

    @Transactional
    public StocktakeResponse create(CreateStocktakeRequest request, UserPrincipal actor) {
        warehouseQueryService.getActiveWarehouse(request.warehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.warehouseId());

        List<StocktakeItem> items = new ArrayList<>();
        for (var reqItem : request.items()) {
            masterDataQueryService.getProduct(reqItem.productId());
            if (reqItem.locationId() != null) {
                warehouseQueryService.getActiveLocation(request.warehouseId(), reqItem.locationId());
            }
            BigDecimal systemQty = inventoryQueryService.getOnHandForWarehouseProduct(reqItem.productId(), request.warehouseId());
            StocktakeItem item = new StocktakeItem();
            item.setProductId(reqItem.productId());
            item.setLocationId(reqItem.locationId());
            item.setSystemQuantity(systemQty);
            items.add(item);
        }

        Stocktake st = new Stocktake();
        st.setStocktakeNumber("ST-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        st.setWarehouseId(request.warehouseId());
        st.setStatus(StocktakeStatus.DRAFT);
        st.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        st.replaceItems(items);

        Stocktake saved = stocktakeRepository.save(st);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.STOCKTAKE_CREATE, actor.getId(), actor.getUsername(), "STOCKTAKE",
                String.valueOf(saved.getId()), "Created stocktake " + saved.getStocktakeNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StocktakeResponse start(Long id, UserPrincipal actor) {
        Stocktake st = stocktakeRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stocktake not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, st.getWarehouseId());
        if (st.getStatus() != StocktakeStatus.DRAFT) {
            throw new BusinessException("Only DRAFT stocktakes can be started");
        }
        st.setStatus(StocktakeStatus.IN_PROGRESS);
        st.setStartedAt(Instant.now());
        Stocktake saved = stocktakeRepository.save(st);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.STOCKTAKE_START, actor.getId(), actor.getUsername(), "STOCKTAKE",
                String.valueOf(saved.getId()), "Started stocktake " + saved.getStocktakeNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StocktakeResponse recordCounts(Long id, RecordStocktakeCountsRequest request, UserPrincipal actor) {
        Stocktake st = stocktakeRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stocktake not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, st.getWarehouseId());
        if (st.getStatus() != StocktakeStatus.IN_PROGRESS) {
            throw new BusinessException("Counts can only be recorded when stocktake is IN_PROGRESS");
        }

        Map<Long, StocktakeItem> itemMap = st.getItems().stream()
                .collect(Collectors.toMap(StocktakeItem::getId, Function.identity()));

        for (var entry : request.counts()) {
            StocktakeItem item = itemMap.get(entry.stocktakeItemId());
            if (item == null) {
                throw new ResourceNotFoundException("Stocktake item not found with id: " + entry.stocktakeItemId());
            }
            item.setCountedQuantity(entry.countedQuantity());
            item.setVarianceQuantity(entry.countedQuantity().subtract(item.getSystemQuantity()));
            item.setVarianceReason(StringUtils.hasText(entry.varianceReason()) ? entry.varianceReason().trim() : null);
            item.setCountedBy(actor.getUsername());
        }

        Stocktake saved = stocktakeRepository.save(st);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.STOCKTAKE_COUNT, actor.getId(), actor.getUsername(), "STOCKTAKE",
                String.valueOf(saved.getId()), "Recorded counts for stocktake " + saved.getStocktakeNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StocktakeResponse complete(Long id, UserPrincipal actor) {
        Stocktake st = stocktakeRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stocktake not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, st.getWarehouseId());
        if (st.getStatus() != StocktakeStatus.IN_PROGRESS) {
            throw new BusinessException("Only IN_PROGRESS stocktakes can be completed");
        }
        boolean anyUncounted = st.getItems().stream().anyMatch(i -> i.getCountedQuantity() == null);
        if (anyUncounted) {
            throw new BusinessException("All stocktake items must have countedQuantity recorded before completion");
        }

        st.setStatus(StocktakeStatus.COMPLETED);
        st.setCompletedAt(Instant.now());
        st.setCompletedBy(actor.getUsername());
        Stocktake saved = stocktakeRepository.save(st);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.STOCKTAKE_COMPLETE, actor.getId(), actor.getUsername(), "STOCKTAKE",
                String.valueOf(saved.getId()), "Completed stocktake " + saved.getStocktakeNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Stocktake Completed",
                "Stocktake " + saved.getStocktakeNumber() + " completed; review variances for adjustment.",
                "INVENTORY", "STOCKTAKE", saved.getId(), Set.of("WAREHOUSE_MANAGER", "MANAGER")
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockAdjustmentResponse requestAdjustment(Long id, UserPrincipal actor) {
        Stocktake st = stocktakeRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stocktake not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, st.getWarehouseId());
        if (st.getStatus() != StocktakeStatus.COMPLETED) {
            throw new BusinessException("Adjustment can only be requested for a COMPLETED stocktake");
        }

        List<CreateAdjustmentRequest.AdjustmentItemInput> diffItems = st.getItems().stream()
                .filter(i -> i.getVarianceQuantity() != null && i.getVarianceQuantity().compareTo(BigDecimal.ZERO) != 0)
                .map(i -> new CreateAdjustmentRequest.AdjustmentItemInput(
                        i.getProductId(),
                        i.getLocationId(),
                        null,
                        i.getVarianceQuantity(),
                        null,
                        i.getVarianceReason() != null ? i.getVarianceReason() : "Stocktake variance"
                ))
                .toList();

        if (diffItems.isEmpty()) {
            throw new BusinessException("No non-zero variances found in stocktake " + st.getStocktakeNumber());
        }

        return adjustmentService.create(
                new CreateAdjustmentRequest(
                        st.getWarehouseId(),
                        st.getId(),
                        "Variance from stocktake " + st.getStocktakeNumber(),
                        "Generated from completed stocktake #" + st.getId(),
                        diffItems
                ),
                actor
        );
    }

    @Transactional
    public StocktakeResponse cancel(Long id, UserPrincipal actor) {
        Stocktake st = stocktakeRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stocktake not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, st.getWarehouseId());
        if (st.getStatus() == StocktakeStatus.COMPLETED) {
            throw new BusinessException("Completed stocktake cannot be cancelled");
        }
        st.setStatus(StocktakeStatus.CANCELLED);
        Stocktake saved = stocktakeRepository.save(st);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.STOCKTAKE_CANCEL, actor.getId(), actor.getUsername(), "STOCKTAKE",
                String.valueOf(saved.getId()), "Cancelled stocktake " + saved.getStocktakeNumber()
        ));
        return toResponse(saved);
    }

    private StocktakeResponse toResponse(Stocktake st) {
        var wh = warehouseQueryService.getWarehouse(st.getWarehouseId());
        Set<Long> prodIds = st.getItems().stream().map(StocktakeItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<StocktakeResponse.StocktakeItemResponse> items = st.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new StocktakeResponse.StocktakeItemResponse(
                            i.getId(), i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getLocationId(), i.getSystemQuantity(), i.getCountedQuantity(),
                            i.getVarianceQuantity(), i.getVarianceReason(), i.getCountedBy()
                    );
                })
                .toList();

        return new StocktakeResponse(
                st.getId(), st.getStocktakeNumber(), st.getWarehouseId(), wh.name(),
                st.getStatus(), st.getNotes(), st.getStartedAt(), st.getCompletedAt(),
                st.getCompletedBy(), st.getCreatedBy(), st.getCreatedAt(), st.getVersion(), items
        );
    }
}
