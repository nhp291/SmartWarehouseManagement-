package com.iscms.backend.sales.issue.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.util.SearchCriteriaUtils;
import com.iscms.backend.common.event.WorkflowNotificationEvent;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.sales.issue.dto.CreateGoodsIssueRequest;
import com.iscms.backend.sales.issue.dto.GoodsIssueResponse;
import com.iscms.backend.sales.issue.entity.DeliveryStatus;
import com.iscms.backend.sales.issue.entity.GoodsIssue;
import com.iscms.backend.sales.issue.entity.GoodsIssueItem;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;
import com.iscms.backend.sales.issue.repository.GoodsIssueRepository;
import com.iscms.backend.sales.order.entity.SalesOrder;
import com.iscms.backend.sales.order.entity.SalesOrderItem;
import com.iscms.backend.sales.order.entity.SalesOrderStatus;
import com.iscms.backend.sales.order.repository.SalesOrderRepository;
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
public class GoodsIssueService {

    private final GoodsIssueRepository issueRepository;
    private final SalesOrderRepository soRepository;
    private final InventoryTransactionService inventoryTransactionService;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<GoodsIssueResponse> list(
            String keyword,
            Long salesOrderId,
            Long warehouseId,
            GoodsIssueStatus status,
            UserPrincipal actor,
            Pageable pageable) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<GoodsIssue> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("issueNumber")));
            }
            if (salesOrderId != null) {
                predicates.add(cb.equal(root.get("salesOrderId"), salesOrderId));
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

        Page<GoodsIssue> page = issueRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(gi -> toResponse(issueRepository.findWithItemsById(gi.getId()).orElse(gi))));
    }

    @Transactional(readOnly = true)
    public GoodsIssueResponse get(Long id, UserPrincipal actor) {
        GoodsIssue gi = issueRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods issue not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gi.getWarehouseId());
        return toResponse(gi);
    }

    @Transactional
    public GoodsIssueResponse create(CreateGoodsIssueRequest request, UserPrincipal actor) {
        SalesOrder so = soRepository.findWithItemsById(request.salesOrderId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sales order not found with id: " + request.salesOrderId()));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());

        if (so.getStatus() != SalesOrderStatus.APPROVED && so.getStatus() != SalesOrderStatus.PROCESSING) {
            throw new BusinessException("Only APPROVED or PROCESSING sales orders can be issued");
        }

        Map<Long, SalesOrderItem> soItemMap = so.getItems().stream()
                .collect(Collectors.toMap(SalesOrderItem::getId, Function.identity()));

        Map<Long, BigDecimal> requestedPerSoItem = new java.util.HashMap<>();
        List<GoodsIssueItem> items = new ArrayList<>();
        for (var reqItem : request.items()) {
            SalesOrderItem soItem = soItemMap.get(reqItem.soItemId());
            if (soItem == null) {
                throw new ResourceNotFoundException(
                        "SO item " + reqItem.soItemId() + " does not belong to SO " + so.getSoNumber());
            }
            if (reqItem.locationId() != null) {
                warehouseQueryService.getActiveLocation(so.getWarehouseId(), reqItem.locationId());
            }
            BigDecimal remaining = soItem.getRemainingQuantity();
            BigDecimal cumulative = requestedPerSoItem.merge(soItem.getId(), reqItem.issuedQuantity(), BigDecimal::add);
            if (cumulative.compareTo(remaining) > 0) {
                throw new BusinessException("Issued quantity (" + cumulative
                        + ") exceeds remaining approved quantity (" + remaining + ") for SO item " + soItem.getId());
            }

            GoodsIssueItem giItem = new GoodsIssueItem();
            giItem.setSoItemId(soItem.getId());
            giItem.setProductId(soItem.getProductId());
            giItem.setLocationId(reqItem.locationId());
            giItem.setLotNumber(StringUtils.hasText(reqItem.lotNumber()) ? reqItem.lotNumber().trim() : null);
            giItem.setRequestedQuantity(remaining);
            giItem.setIssuedQuantity(reqItem.issuedQuantity());
            giItem.setUnitPrice(soItem.getUnitPrice());
            items.add(giItem);
        }

        GoodsIssue gi = new GoodsIssue();
        gi.setIssueNumber("GI-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        gi.setSalesOrderId(so.getId());
        gi.setWarehouseId(so.getWarehouseId());
        gi.setStatus(GoodsIssueStatus.DRAFT);
        gi.setDeliveryStatus(DeliveryStatus.PREPARING);
        gi.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        gi.setPreparedBy(actor.getUsername());
        gi.replaceItems(items);

        GoodsIssue saved = issueRepository.save(gi);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ISSUE_CREATE, actor.getId(), actor.getUsername(), "GOODS_ISSUE",
                String.valueOf(saved.getId()), "Created goods issue " + saved.getIssueNumber()));
        return toResponse(saved);
    }

    @Transactional
    public GoodsIssueResponse submit(Long id, UserPrincipal actor) {
        GoodsIssue gi = issueRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods issue not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gi.getWarehouseId());
        if (gi.getStatus() != GoodsIssueStatus.DRAFT) {
            throw new BusinessException("Only DRAFT goods issues can be submitted");
        }
        gi.setStatus(GoodsIssueStatus.PENDING);
        gi.setSubmittedBy(actor.getUsername());
        gi.setSubmittedAt(Instant.now());
        GoodsIssue saved = issueRepository.save(gi);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ISSUE_SUBMIT, actor.getId(), actor.getUsername(), "GOODS_ISSUE",
                String.valueOf(saved.getId()), "Submitted goods issue " + saved.getIssueNumber()));
        return toResponse(saved);
    }

    @Transactional
    public GoodsIssueResponse confirm(Long id, UserPrincipal actor) {
        GoodsIssue gi = issueRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods issue not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gi.getWarehouseId());

        if (gi.getStatus() == GoodsIssueStatus.CONFIRMED) {
            throw new ConflictException("Goods issue " + gi.getIssueNumber() + " has already been confirmed");
        }
        if (gi.getStatus() == GoodsIssueStatus.CANCELLED) {
            throw new BusinessException("Cancelled goods issue cannot be confirmed");
        }

        SalesOrder so = soRepository.findByIdForUpdate(gi.getSalesOrderId())
                .orElseThrow(
                        () -> new ResourceNotFoundException("Sales order not found with id: " + gi.getSalesOrderId()));
        if (so.getStatus() != SalesOrderStatus.APPROVED && so.getStatus() != SalesOrderStatus.PROCESSING) {
            throw new BusinessException("Sales order " + so.getSoNumber() + " is not open for outbound issue");
        }

        Map<Long, SalesOrderItem> soItemMap = so.getItems().stream()
                .collect(Collectors.toMap(SalesOrderItem::getId, Function.identity()));

        for (GoodsIssueItem giItem : gi.getItems()) {
            SalesOrderItem soItem = soItemMap.get(giItem.getSoItemId());
            if (soItem == null) {
                throw new BusinessException("Invalid SO item reference " + giItem.getSoItemId());
            }
            BigDecimal remaining = soItem.getRemainingQuantity();
            if (giItem.getIssuedQuantity().compareTo(remaining) > 0) {
                throw new BusinessException("Cannot confirm issue: issued quantity (" + giItem.getIssuedQuantity()
                        + ") exceeds remaining approved quantity (" + remaining + ")");
            }

            soItem.setIssuedQuantity(soItem.getIssuedQuantity().add(giItem.getIssuedQuantity()));
            inventoryTransactionService.recordOutbound(new InventoryTransactionService.OutboundCommand(
                    giItem.getProductId(),
                    gi.getWarehouseId(),
                    giItem.getLocationId(),
                    giItem.getLotNumber(),
                    giItem.getIssuedQuantity(),
                    true,
                    "GOODS_ISSUE",
                    gi.getId(),
                    giItem.getId(),
                    gi.getIssueNumber(),
                    "Outbound for SO " + so.getSoNumber(),
                    actor.getUsername()));
        }

        boolean allShipped = so.getItems().stream()
                .allMatch(i -> i.getIssuedQuantity().compareTo(i.getOrderedQuantity()) >= 0);
        so.setStatus(allShipped ? SalesOrderStatus.SHIPPED : SalesOrderStatus.PROCESSING);
        soRepository.save(so);

        gi.setStatus(GoodsIssueStatus.CONFIRMED);
        gi.setDeliveryStatus(DeliveryStatus.DISPATCHED);
        gi.setConfirmedBy(actor.getUsername());
        gi.setConfirmedAt(Instant.now());
        GoodsIssue saved = issueRepository.save(gi);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ISSUE_CONFIRM, actor.getId(), actor.getUsername(), "GOODS_ISSUE",
                String.valueOf(saved.getId()), "Confirmed goods issue " + saved.getIssueNumber()));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Goods Issue Confirmed",
                "Issue " + saved.getIssueNumber() + " for SO " + so.getSoNumber() + " dispatched.",
                "ISSUE", "GOODS_ISSUE", saved.getId(), Set.of("SALES_STAFF", "MANAGER")));
        return toResponse(saved);
    }

    @Transactional
    public GoodsIssueResponse markDelivered(Long id, UserPrincipal actor) {
        GoodsIssue gi = issueRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods issue not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gi.getWarehouseId());
        if (gi.getStatus() != GoodsIssueStatus.CONFIRMED) {
            throw new BusinessException("Only CONFIRMED goods issues can be marked delivered");
        }
        gi.setDeliveryStatus(DeliveryStatus.DELIVERED);
        GoodsIssue saved = issueRepository.save(gi);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ISSUE_CONFIRM, actor.getId(), actor.getUsername(), "GOODS_ISSUE",
                String.valueOf(saved.getId()), "Marked goods issue " + saved.getIssueNumber() + " as DELIVERED"));
        return toResponse(saved);
    }

    @Transactional
    public GoodsIssueResponse cancel(Long id, UserPrincipal actor) {
        GoodsIssue gi = issueRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods issue not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gi.getWarehouseId());
        if (gi.getStatus() == GoodsIssueStatus.CONFIRMED) {
            throw new BusinessException("Confirmed goods issue cannot be cancelled");
        }
        gi.setStatus(GoodsIssueStatus.CANCELLED);
        GoodsIssue saved = issueRepository.save(gi);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ISSUE_CANCEL, actor.getId(), actor.getUsername(), "GOODS_ISSUE",
                String.valueOf(saved.getId()), "Cancelled goods issue " + saved.getIssueNumber()));
        return toResponse(saved);
    }

    private GoodsIssueResponse toResponse(GoodsIssue gi) {
        SalesOrder so = soRepository.findById(gi.getSalesOrderId()).orElse(null);
        var wh = warehouseQueryService.getWarehouse(gi.getWarehouseId());
        Set<Long> prodIds = gi.getItems().stream().map(GoodsIssueItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<GoodsIssueResponse.GoodsIssueItemResponse> items = gi.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new GoodsIssueResponse.GoodsIssueItemResponse(
                            i.getId(), i.getSoItemId(), i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getLocationId(), i.getLotNumber(),
                            i.getRequestedQuantity(), i.getIssuedQuantity(), i.getUnitPrice());
                })
                .toList();

        return new GoodsIssueResponse(
                gi.getId(), gi.getIssueNumber(), gi.getSalesOrderId(),
                so != null ? so.getSoNumber() : null,
                gi.getWarehouseId(), wh.name(),
                gi.getStatus(), gi.getDeliveryStatus(), gi.getNotes(),
                gi.getPreparedBy(), gi.getSubmittedBy(), gi.getSubmittedAt(),
                gi.getConfirmedBy(), gi.getConfirmedAt(),
                gi.getCreatedBy(), gi.getCreatedAt(), gi.getVersion(), items);
    }
}
