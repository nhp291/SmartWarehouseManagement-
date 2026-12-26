package com.iscms.backend.sales.order.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.util.SearchCriteriaUtils;
import com.iscms.backend.common.event.WorkflowNotificationEvent;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.common.validation.MakerCheckerValidator;
import com.iscms.backend.inventory.service.InventoryQueryService;
import com.iscms.backend.inventory.service.InventoryTransactionService;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;
import com.iscms.backend.sales.issue.repository.GoodsIssueRepository;
import com.iscms.backend.sales.order.dto.CreateSalesOrderRequest;
import com.iscms.backend.sales.order.dto.RejectSalesOrderRequest;
import com.iscms.backend.sales.order.dto.SalesOrderResponse;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SalesOrderService {

    private final SalesOrderRepository soRepository;
    private final GoodsIssueRepository issueRepository;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final InventoryQueryService inventoryQueryService;
    private final InventoryTransactionService inventoryTransactionService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<SalesOrderResponse> list(
            String keyword,
            Long customerId,
            Long warehouseId,
            SalesOrderStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<SalesOrder> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("soNumber")));
            }
            if (customerId != null) {
                predicates.add(cb.equal(root.get("customerId"), customerId));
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

        Page<SalesOrder> page = soRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(so -> toResponse(soRepository.findWithItemsById(so.getId()).orElse(so))));
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse get(Long id, UserPrincipal actor) {
        SalesOrder so = soRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        return toResponse(so);
    }

    @Transactional
    public SalesOrderResponse create(CreateSalesOrderRequest request, UserPrincipal actor) {
        masterDataQueryService.getActiveCustomer(request.customerId());
        warehouseQueryService.getActiveWarehouse(request.warehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.warehouseId());

        SalesOrder so = new SalesOrder();
        so.setSoNumber("SO-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        so.setCustomerId(request.customerId());
        so.setWarehouseId(request.warehouseId());
        so.setOrderDate(request.orderDate() != null ? request.orderDate() : LocalDate.now());
        so.setRequestedDeliveryDate(request.requestedDeliveryDate());
        so.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        so.setStatus(SalesOrderStatus.DRAFT);
        so.replaceItems(buildItems(request.items()));

        SalesOrder saved = soRepository.save(so);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_CREATE, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Created SO " + saved.getSoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse update(Long id, CreateSalesOrderRequest request, UserPrincipal actor) {
        SalesOrder so = soRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        if (so.getStatus() != SalesOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT sales orders can be updated");
        }

        masterDataQueryService.getActiveCustomer(request.customerId());
        warehouseQueryService.getActiveWarehouse(request.warehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.warehouseId());

        so.setCustomerId(request.customerId());
        so.setWarehouseId(request.warehouseId());
        so.setOrderDate(request.orderDate() != null ? request.orderDate() : so.getOrderDate());
        so.setRequestedDeliveryDate(request.requestedDeliveryDate());
        so.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        so.replaceItems(buildItems(request.items()));

        SalesOrder saved = soRepository.save(so);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_UPDATE, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Updated SO " + saved.getSoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse submit(Long id, UserPrincipal actor) {
        SalesOrder so = soRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        if (so.getStatus() != SalesOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT sales orders can be submitted");
        }
        // Check available stock before submission
        for (SalesOrderItem item : so.getItems()) {
            var avail = inventoryQueryService.getAvailability(item.getProductId(), so.getWarehouseId(), actor);
            if (avail.available().compareTo(item.getOrderedQuantity()) < 0) {
                throw new BusinessException("Insufficient available stock for product " + item.getProductId()
                        + " (available: " + avail.available() + ", ordered: " + item.getOrderedQuantity() + ")");
            }
        }

        so.setStatus(SalesOrderStatus.PENDING);
        so.setSubmittedBy(actor.getUsername());
        so.setSubmittedAt(Instant.now());
        SalesOrder saved = soRepository.save(so);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_SUBMIT, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Submitted SO " + saved.getSoNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Sales Order Pending Approval",
                "SO " + saved.getSoNumber() + " submitted by " + actor.getUsername() + " awaits approval.",
                "SALES", "SALES_ORDER", saved.getId(), Set.of("MANAGER", "ADMIN")
        ));
        return toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse approve(Long id, UserPrincipal actor) {
        SalesOrder so = soRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        if (so.getStatus() != SalesOrderStatus.PENDING) {
            throw new BusinessException("Only PENDING sales orders can be approved");
        }
        MakerCheckerValidator.assertDifferentActor(so.getCreatedBy(), actor.getUsername(), "sales order");
        if (so.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(so.getSubmittedBy(), actor.getUsername(), "sales order");
        }

        // Reserve stock atomically to prevent concurrent orders from overselling
        for (SalesOrderItem item : so.getItems()) {
            inventoryTransactionService.reserveStock(new InventoryTransactionService.ReserveCommand(
                    item.getProductId(), so.getWarehouseId(), item.getOrderedQuantity()
            ));
        }

        so.setStatus(SalesOrderStatus.APPROVED);
        so.setApprovedBy(actor.getUsername());
        so.setApprovedAt(Instant.now());
        SalesOrder saved = soRepository.save(so);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_APPROVE, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Approved SO " + saved.getSoNumber() + " and reserved stock"
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Sales Order Approved",
                "SO " + saved.getSoNumber() + " approved; stock reserved for fulfillment.",
                "SALES", "SALES_ORDER", saved.getId(), Set.of("SALES_STAFF", "WAREHOUSE_MANAGER")
        ));
        return toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse reject(Long id, RejectSalesOrderRequest request, UserPrincipal actor) {
        SalesOrder so = soRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        if (so.getStatus() != SalesOrderStatus.PENDING) {
            throw new BusinessException("Only PENDING sales orders can be rejected");
        }
        MakerCheckerValidator.assertDifferentActor(so.getCreatedBy(), actor.getUsername(), "sales order");
        if (so.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(so.getSubmittedBy(), actor.getUsername(), "sales order");
        }

        String reason = request != null && StringUtils.hasText(request.reason()) ? request.reason().trim() : "Rejected";
        so.setStatus(SalesOrderStatus.REJECTED);
        so.setRejectionReason(reason);
        SalesOrder saved = soRepository.save(so);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_REJECT, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Rejected SO " + saved.getSoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse cancel(Long id, UserPrincipal actor) {
        SalesOrder so = soRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());

        if (so.getStatus() != SalesOrderStatus.DRAFT
                && so.getStatus() != SalesOrderStatus.PENDING
                && so.getStatus() != SalesOrderStatus.APPROVED) {
            throw new BusinessException("Sales order in status " + so.getStatus() + " cannot be cancelled");
        }
        boolean anyIssued = so.getItems().stream()
                .anyMatch(i -> i.getIssuedQuantity().compareTo(BigDecimal.ZERO) > 0);
        if (anyIssued || issueRepository.existsBySalesOrderIdAndStatusNot(id, GoodsIssueStatus.CANCELLED)) {
            throw new BusinessException("Cannot cancel sales order that already has active goods issues");
        }

        if (so.getStatus() == SalesOrderStatus.APPROVED) {
            for (SalesOrderItem item : so.getItems()) {
                inventoryTransactionService.releaseReservation(new InventoryTransactionService.ReleaseCommand(
                        item.getProductId(), so.getWarehouseId(), item.getOrderedQuantity()
                ));
            }
        }

        so.setStatus(SalesOrderStatus.CANCELLED);
        SalesOrder saved = soRepository.save(so);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_CANCEL, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Cancelled SO " + saved.getSoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse complete(Long id, UserPrincipal actor) {
        SalesOrder so = soRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        if (so.getStatus() != SalesOrderStatus.SHIPPED) {
            throw new BusinessException("Only SHIPPED sales orders can be marked COMPLETED");
        }
        so.setStatus(SalesOrderStatus.COMPLETED);
        SalesOrder saved = soRepository.save(so);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_COMPLETE, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(saved.getId()), "Completed SO " + saved.getSoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id, UserPrincipal actor) {
        SalesOrder so = soRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sales order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, so.getWarehouseId());
        if (so.getStatus() != SalesOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT sales orders can be deleted");
        }
        if (issueRepository.existsBySalesOrderIdAndStatusNot(id, GoodsIssueStatus.CANCELLED)) {
            throw new ConflictException("Cannot delete sales order with active goods issues");
        }
        soRepository.delete(so);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.SO_DELETE, actor.getId(), actor.getUsername(), "SALES_ORDER",
                String.valueOf(id), "Deleted SO " + so.getSoNumber()
        ));
    }

    private List<SalesOrderItem> buildItems(List<CreateSalesOrderRequest.SalesOrderItemRequest> requests) {
        List<SalesOrderItem> items = new ArrayList<>();
        for (var req : requests) {
            var prod = masterDataQueryService.getActiveProduct(req.productId());
            BigDecimal price = req.unitPrice() != null ? req.unitPrice() : prod.sellingPrice();
            SalesOrderItem item = new SalesOrderItem();
            item.setProductId(req.productId());
            item.setOrderedQuantity(req.orderedQuantity());
            item.setIssuedQuantity(BigDecimal.ZERO);
            item.setUnitPrice(price);
            item.setLineTotal(req.orderedQuantity().multiply(price));
            items.add(item);
        }
        return items;
    }

    private SalesOrderResponse toResponse(SalesOrder so) {
        var customer = masterDataQueryService.getCustomer(so.getCustomerId());
        var wh = warehouseQueryService.getWarehouse(so.getWarehouseId());
        Set<Long> prodIds = so.getItems().stream().map(SalesOrderItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<SalesOrderResponse.SalesOrderItemResponse> itemResponses = so.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new SalesOrderResponse.SalesOrderItemResponse(
                            i.getId(), i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getOrderedQuantity(), i.getIssuedQuantity(), i.getRemainingQuantity(),
                            i.getUnitPrice(), i.getLineTotal()
                    );
                })
                .toList();

        return new SalesOrderResponse(
                so.getId(), so.getSoNumber(), so.getCustomerId(), customer.name(),
                so.getWarehouseId(), wh.name(), so.getOrderDate(), so.getRequestedDeliveryDate(),
                so.getStatus(), so.getTotalAmount(), so.getNotes(),
                so.getSubmittedBy(), so.getSubmittedAt(),
                so.getApprovedBy(), so.getApprovedAt(), so.getRejectionReason(),
                so.getCreatedBy(), so.getCreatedAt(), so.getUpdatedAt(), so.getVersion(), itemResponses
        );
    }
}
