package com.iscms.backend.inventory.adjustment.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.util.SearchCriteriaUtils;
import com.iscms.backend.common.event.WorkflowNotificationEvent;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.common.validation.MakerCheckerValidator;
import com.iscms.backend.inventory.adjustment.dto.CreateAdjustmentRequest;
import com.iscms.backend.inventory.adjustment.dto.StockAdjustmentResponse;
import com.iscms.backend.inventory.adjustment.entity.StockAdjustment;
import com.iscms.backend.inventory.adjustment.entity.StockAdjustmentItem;
import com.iscms.backend.inventory.adjustment.entity.StockAdjustmentStatus;
import com.iscms.backend.inventory.adjustment.repository.StockAdjustmentRepository;
import com.iscms.backend.inventory.service.InventoryTransactionService;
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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StockAdjustmentService {

    private final StockAdjustmentRepository adjustmentRepository;
    private final InventoryTransactionService inventoryTransactionService;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<StockAdjustmentResponse> list(
            String keyword,
            Long warehouseId,
            StockAdjustmentStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<StockAdjustment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("adjustmentNumber")));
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

        Page<StockAdjustment> page = adjustmentRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(a -> toResponse(adjustmentRepository.findWithItemsById(a.getId()).orElse(a))));
    }

    @Transactional(readOnly = true)
    public StockAdjustmentResponse get(Long id, UserPrincipal actor) {
        StockAdjustment adj = adjustmentRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, adj.getWarehouseId());
        return toResponse(adj);
    }

    @Transactional
    public StockAdjustmentResponse create(CreateAdjustmentRequest request, UserPrincipal actor) {
        warehouseQueryService.getActiveWarehouse(request.warehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.warehouseId());

        List<StockAdjustmentItem> items = new ArrayList<>();
        for (var reqItem : request.items()) {
            if (reqItem.quantityDelta().compareTo(BigDecimal.ZERO) == 0) {
                throw new BusinessException("Adjustment quantityDelta cannot be zero");
            }
            masterDataQueryService.getProduct(reqItem.productId());
            if (reqItem.locationId() != null) {
                warehouseQueryService.getActiveLocation(request.warehouseId(), reqItem.locationId());
            }
            StockAdjustmentItem item = new StockAdjustmentItem();
            item.setProductId(reqItem.productId());
            item.setLocationId(reqItem.locationId());
            item.setLotNumber(StringUtils.hasText(reqItem.lotNumber()) ? reqItem.lotNumber().trim() : null);
            item.setQuantityDelta(reqItem.quantityDelta());
            item.setUnitCost(reqItem.unitCost());
            item.setReason(StringUtils.hasText(reqItem.reason()) ? reqItem.reason().trim() : null);
            items.add(item);
        }

        StockAdjustment adj = new StockAdjustment();
        adj.setAdjustmentNumber("ADJ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        adj.setWarehouseId(request.warehouseId());
        adj.setStocktakeId(request.stocktakeId());
        adj.setStatus(StockAdjustmentStatus.DRAFT);
        adj.setReason(request.reason().trim());
        adj.setEvidenceNote(StringUtils.hasText(request.evidenceNote()) ? request.evidenceNote().trim() : null);
        adj.replaceItems(items);

        StockAdjustment saved = adjustmentRepository.save(adj);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ADJUSTMENT_CREATE, actor.getId(), actor.getUsername(), "STOCK_ADJUSTMENT",
                String.valueOf(saved.getId()), "Created adjustment " + saved.getAdjustmentNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockAdjustmentResponse submit(Long id, UserPrincipal actor) {
        StockAdjustment adj = adjustmentRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, adj.getWarehouseId());
        if (adj.getStatus() != StockAdjustmentStatus.DRAFT) {
            throw new BusinessException("Only DRAFT stock adjustments can be submitted");
        }
        adj.setStatus(StockAdjustmentStatus.PENDING);
        adj.setSubmittedBy(actor.getUsername());
        adj.setSubmittedAt(Instant.now());
        StockAdjustment saved = adjustmentRepository.save(adj);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ADJUSTMENT_SUBMIT, actor.getId(), actor.getUsername(), "STOCK_ADJUSTMENT",
                String.valueOf(saved.getId()), "Submitted adjustment " + saved.getAdjustmentNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Stock Adjustment Pending Approval",
                "Adjustment " + saved.getAdjustmentNumber() + " submitted by " + actor.getUsername() + " awaits approval.",
                "INVENTORY", "STOCK_ADJUSTMENT", saved.getId(), Set.of("MANAGER", "ADMIN")
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockAdjustmentResponse approve(Long id, UserPrincipal actor) {
        StockAdjustment adj = adjustmentRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, adj.getWarehouseId());
        if (adj.getStatus() != StockAdjustmentStatus.PENDING) {
            throw new BusinessException("Only PENDING stock adjustments can be approved");
        }
        MakerCheckerValidator.assertDifferentActor(adj.getCreatedBy(), actor.getUsername(), "stock adjustment");
        if (adj.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(adj.getSubmittedBy(), actor.getUsername(), "stock adjustment");
        }

        adj.setStatus(StockAdjustmentStatus.APPROVED);
        adj.setApprovedBy(actor.getUsername());
        adj.setApprovedAt(Instant.now());
        StockAdjustment saved = adjustmentRepository.save(adj);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ADJUSTMENT_APPROVE, actor.getId(), actor.getUsername(), "STOCK_ADJUSTMENT",
                String.valueOf(saved.getId()), "Approved adjustment " + saved.getAdjustmentNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockAdjustmentResponse reject(Long id, String reason, UserPrincipal actor) {
        StockAdjustment adj = adjustmentRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, adj.getWarehouseId());
        if (adj.getStatus() != StockAdjustmentStatus.PENDING) {
            throw new BusinessException("Only PENDING stock adjustments can be rejected");
        }
        MakerCheckerValidator.assertDifferentActor(adj.getCreatedBy(), actor.getUsername(), "stock adjustment");
        if (adj.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(adj.getSubmittedBy(), actor.getUsername(), "stock adjustment");
        }

        adj.setStatus(StockAdjustmentStatus.REJECTED);
        adj.setRejectionReason(StringUtils.hasText(reason) ? reason.trim() : "Rejected");
        StockAdjustment saved = adjustmentRepository.save(adj);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ADJUSTMENT_REJECT, actor.getId(), actor.getUsername(), "STOCK_ADJUSTMENT",
                String.valueOf(saved.getId()), "Rejected adjustment " + saved.getAdjustmentNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockAdjustmentResponse confirm(Long id, UserPrincipal actor) {
        StockAdjustment adj = adjustmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, adj.getWarehouseId());

        if (adj.getStatus() == StockAdjustmentStatus.CONFIRMED) {
            throw new ConflictException("Stock adjustment " + adj.getAdjustmentNumber() + " has already been confirmed");
        }
        if (adj.getStatus() != StockAdjustmentStatus.APPROVED) {
            throw new BusinessException("Only APPROVED stock adjustments can be confirmed");
        }

        for (StockAdjustmentItem item : adj.getItems()) {
            inventoryTransactionService.recordAdjustment(new InventoryTransactionService.AdjustmentCommand(
                    item.getProductId(),
                    adj.getWarehouseId(),
                    item.getLocationId(),
                    item.getLotNumber(),
                    item.getQuantityDelta(),
                    item.getUnitCost(),
                    "STOCK_ADJUSTMENT",
                    adj.getId(),
                    item.getId(),
                    adj.getAdjustmentNumber(),
                    item.getReason() != null ? item.getReason() : adj.getReason(),
                    actor.getUsername()
            ));
        }

        adj.setStatus(StockAdjustmentStatus.CONFIRMED);
        adj.setConfirmedBy(actor.getUsername());
        adj.setConfirmedAt(Instant.now());
        StockAdjustment saved = adjustmentRepository.save(adj);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ADJUSTMENT_CONFIRM, actor.getId(), actor.getUsername(), "STOCK_ADJUSTMENT",
                String.valueOf(saved.getId()), "Confirmed adjustment " + saved.getAdjustmentNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockAdjustmentResponse cancel(Long id, UserPrincipal actor) {
        StockAdjustment adj = adjustmentRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, adj.getWarehouseId());
        if (adj.getStatus() == StockAdjustmentStatus.CONFIRMED) {
            throw new BusinessException("Confirmed stock adjustment cannot be cancelled");
        }
        adj.setStatus(StockAdjustmentStatus.CANCELLED);
        StockAdjustment saved = adjustmentRepository.save(adj);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ADJUSTMENT_CANCEL, actor.getId(), actor.getUsername(), "STOCK_ADJUSTMENT",
                String.valueOf(saved.getId()), "Cancelled adjustment " + saved.getAdjustmentNumber()
        ));
        return toResponse(saved);
    }

    private StockAdjustmentResponse toResponse(StockAdjustment adj) {
        var wh = warehouseQueryService.getWarehouse(adj.getWarehouseId());
        Set<Long> prodIds = adj.getItems().stream().map(StockAdjustmentItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<StockAdjustmentResponse.StockAdjustmentItemResponse> items = adj.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new StockAdjustmentResponse.StockAdjustmentItemResponse(
                            i.getId(), i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getLocationId(), i.getLotNumber(), i.getQuantityDelta(), i.getUnitCost(), i.getReason()
                    );
                })
                .toList();

        return new StockAdjustmentResponse(
                adj.getId(), adj.getAdjustmentNumber(), adj.getWarehouseId(), wh.name(),
                adj.getStocktakeId(), adj.getStatus(), adj.getReason(), adj.getEvidenceNote(),
                adj.getSubmittedBy(), adj.getSubmittedAt(),
                adj.getApprovedBy(), adj.getApprovedAt(), adj.getRejectionReason(),
                adj.getConfirmedBy(), adj.getConfirmedAt(),
                adj.getCreatedBy(), adj.getCreatedAt(), adj.getVersion(), items
        );
    }
}
