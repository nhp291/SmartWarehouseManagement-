package com.iscms.backend.purchase.order.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.util.SearchCriteriaUtils;
import com.iscms.backend.common.event.WorkflowNotificationEvent;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.common.validation.MakerCheckerValidator;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.purchase.order.dto.CreatePurchaseOrderRequest;
import com.iscms.backend.purchase.order.dto.PurchaseOrderHistoryResponse;
import com.iscms.backend.purchase.order.dto.PurchaseOrderItemRequest;
import com.iscms.backend.purchase.order.dto.PurchaseOrderResponse;
import com.iscms.backend.purchase.order.dto.RejectPurchaseOrderRequest;
import com.iscms.backend.purchase.order.entity.PurchaseOrder;
import com.iscms.backend.purchase.order.entity.PurchaseOrderHistory;
import com.iscms.backend.purchase.order.entity.PurchaseOrderItem;
import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;
import com.iscms.backend.purchase.order.repository.PurchaseOrderHistoryRepository;
import com.iscms.backend.purchase.order.repository.PurchaseOrderRepository;
import com.iscms.backend.purchase.receipt.entity.GoodsReceiptStatus;
import com.iscms.backend.purchase.receipt.repository.GoodsReceiptRepository;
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
public class PurchaseOrderService {

    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderHistoryRepository historyRepository;
    private final GoodsReceiptRepository receiptRepository;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<PurchaseOrderResponse> list(
            String keyword,
            Long supplierId,
            Long warehouseId,
            PurchaseOrderStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<PurchaseOrder> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("poNumber")));
            }
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplierId"), supplierId));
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

        Page<PurchaseOrder> page = poRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(po -> toResponse(poRepository.findWithItemsById(po.getId()).orElse(po))));
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse get(Long id, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        return toResponse(po);
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderHistoryResponse> getHistory(Long id, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        return historyRepository.findByPurchaseOrderIdOrderByActedAtAsc(id).stream()
                .map(h -> new PurchaseOrderHistoryResponse(
                        h.getId(), h.getFromStatus(), h.getToStatus(), h.getAction(),
                        h.getActorUsername(), h.getComment(), h.getActedAt()
                ))
                .toList();
    }

    @Transactional
    public PurchaseOrderResponse create(CreatePurchaseOrderRequest request, UserPrincipal actor) {
        masterDataQueryService.getActiveSupplier(request.supplierId());
        warehouseQueryService.getActiveWarehouse(request.warehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.warehouseId());

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        po.setSupplierId(request.supplierId());
        po.setWarehouseId(request.warehouseId());
        po.setOrderDate(request.orderDate() != null ? request.orderDate() : LocalDate.now());
        po.setExpectedDate(request.expectedDate());
        po.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        po.setStatus(PurchaseOrderStatus.DRAFT);
        po.replaceItems(buildItems(request.items()));

        PurchaseOrder saved = poRepository.save(po);
        recordHistory(saved.getId(), null, PurchaseOrderStatus.DRAFT, "CREATE", actor.getUsername(), "Created draft PO");
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_CREATE, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(saved.getId()), "Created PO " + saved.getPoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse update(Long id, CreatePurchaseOrderRequest request, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT purchase orders can be updated");
        }

        masterDataQueryService.getActiveSupplier(request.supplierId());
        warehouseQueryService.getActiveWarehouse(request.warehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.warehouseId());

        po.setSupplierId(request.supplierId());
        po.setWarehouseId(request.warehouseId());
        po.setOrderDate(request.orderDate() != null ? request.orderDate() : po.getOrderDate());
        po.setExpectedDate(request.expectedDate());
        po.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        po.replaceItems(buildItems(request.items()));

        PurchaseOrder saved = poRepository.save(po);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_UPDATE, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(saved.getId()), "Updated PO " + saved.getPoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse submit(Long id, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT purchase orders can be submitted");
        }
        if (po.getItems().isEmpty()) {
            throw new BusinessException("Purchase order must contain at least one item before submission");
        }

        po.setStatus(PurchaseOrderStatus.PENDING);
        po.setSubmittedBy(actor.getUsername());
        po.setSubmittedAt(Instant.now());
        PurchaseOrder saved = poRepository.save(po);

        recordHistory(saved.getId(), PurchaseOrderStatus.DRAFT, PurchaseOrderStatus.PENDING,
                "SUBMIT", actor.getUsername(), "Submitted for approval");
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_SUBMIT, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(saved.getId()), "Submitted PO " + saved.getPoNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Purchase Order Pending Approval",
                "PO " + saved.getPoNumber() + " submitted by " + actor.getUsername() + " awaits approval.",
                "PURCHASE", "PURCHASE_ORDER", saved.getId(), Set.of("MANAGER", "ADMIN")
        ));
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse approve(Long id, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        if (po.getStatus() != PurchaseOrderStatus.PENDING) {
            throw new BusinessException("Only PENDING purchase orders can be approved");
        }
        MakerCheckerValidator.assertDifferentActor(po.getCreatedBy(), actor.getUsername(), "purchase order");
        if (po.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(po.getSubmittedBy(), actor.getUsername(), "purchase order");
        }

        po.setStatus(PurchaseOrderStatus.APPROVED);
        po.setApprovedBy(actor.getUsername());
        po.setApprovedAt(Instant.now());
        PurchaseOrder saved = poRepository.save(po);

        recordHistory(saved.getId(), PurchaseOrderStatus.PENDING, PurchaseOrderStatus.APPROVED,
                "APPROVE", actor.getUsername(), "Approved PO");
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_APPROVE, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(saved.getId()), "Approved PO " + saved.getPoNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Purchase Order Approved",
                "PO " + saved.getPoNumber() + " was approved by " + actor.getUsername() + ".",
                "PURCHASE", "PURCHASE_ORDER", saved.getId(), Set.of("PURCHASING_STAFF", "WAREHOUSE_MANAGER")
        ));
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse reject(Long id, RejectPurchaseOrderRequest request, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        if (po.getStatus() != PurchaseOrderStatus.PENDING) {
            throw new BusinessException("Only PENDING purchase orders can be rejected");
        }
        MakerCheckerValidator.assertDifferentActor(po.getCreatedBy(), actor.getUsername(), "purchase order");
        if (po.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(po.getSubmittedBy(), actor.getUsername(), "purchase order");
        }

        String reason = request != null && StringUtils.hasText(request.reason()) ? request.reason().trim() : "Rejected";
        po.setStatus(PurchaseOrderStatus.REJECTED);
        po.setRejectionReason(reason);
        PurchaseOrder saved = poRepository.save(po);

        recordHistory(saved.getId(), PurchaseOrderStatus.PENDING, PurchaseOrderStatus.REJECTED,
                "REJECT", actor.getUsername(), reason);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_REJECT, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(saved.getId()), "Rejected PO " + saved.getPoNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Purchase Order Rejected",
                "PO " + saved.getPoNumber() + " was rejected: " + reason,
                "PURCHASE", "PURCHASE_ORDER", saved.getId(), Set.of("WAREHOUSE_MANAGER", "PURCHASING_STAFF")
        ));
        return toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse cancel(Long id, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());

        if (po.getStatus() != PurchaseOrderStatus.DRAFT
                && po.getStatus() != PurchaseOrderStatus.PENDING
                && po.getStatus() != PurchaseOrderStatus.APPROVED) {
            throw new BusinessException("Purchase order in status " + po.getStatus() + " cannot be cancelled");
        }
        boolean anyReceived = po.getItems().stream()
                .anyMatch(i -> i.getReceivedQuantity().compareTo(BigDecimal.ZERO) > 0);
        if (anyReceived || receiptRepository.existsByPurchaseOrderIdAndStatusNot(id, GoodsReceiptStatus.CANCELLED)) {
            throw new BusinessException("Cannot cancel purchase order that already has active goods receipts");
        }

        PurchaseOrderStatus prev = po.getStatus();
        po.setStatus(PurchaseOrderStatus.CANCELLED);
        PurchaseOrder saved = poRepository.save(po);

        recordHistory(saved.getId(), prev, PurchaseOrderStatus.CANCELLED, "CANCEL", actor.getUsername(), "Cancelled PO");
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_CANCEL, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(saved.getId()), "Cancelled PO " + saved.getPoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BusinessException("Only DRAFT purchase orders can be deleted");
        }
        if (receiptRepository.existsByPurchaseOrderIdAndStatusNot(id, GoodsReceiptStatus.CANCELLED)) {
            throw new ConflictException("Cannot delete purchase order with active goods receipts");
        }
        poRepository.delete(po);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.PO_DELETE, actor.getId(), actor.getUsername(), "PURCHASE_ORDER",
                String.valueOf(id), "Deleted PO " + po.getPoNumber()
        ));
    }

    private List<PurchaseOrderItem> buildItems(List<PurchaseOrderItemRequest> requests) {
        List<PurchaseOrderItem> items = new ArrayList<>();
        for (PurchaseOrderItemRequest req : requests) {
            masterDataQueryService.getActiveProduct(req.productId());
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setProductId(req.productId());
            item.setOrderedQuantity(req.orderedQuantity());
            item.setReceivedQuantity(BigDecimal.ZERO);
            item.setUnitPrice(req.unitPrice());
            item.setLineTotal(req.orderedQuantity().multiply(req.unitPrice()));
            items.add(item);
        }
        return items;
    }

    private void recordHistory(
            Long poId,
            PurchaseOrderStatus from,
            PurchaseOrderStatus to,
            String action,
            String actor,
            String comment
    ) {
        PurchaseOrderHistory history = new PurchaseOrderHistory();
        history.setPurchaseOrderId(poId);
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setAction(action);
        history.setActorUsername(actor);
        history.setComment(comment);
        history.setActedAt(Instant.now());
        historyRepository.save(history);
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder po) {
        var supplier = masterDataQueryService.getSupplier(po.getSupplierId());
        var warehouse = warehouseQueryService.getWarehouse(po.getWarehouseId());
        Set<Long> prodIds = po.getItems().stream().map(PurchaseOrderItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<PurchaseOrderResponse.PurchaseOrderItemResponse> itemResponses = po.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new PurchaseOrderResponse.PurchaseOrderItemResponse(
                            i.getId(),
                            i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getOrderedQuantity(),
                            i.getReceivedQuantity(),
                            i.getRemainingQuantity(),
                            i.getUnitPrice(),
                            i.getLineTotal()
                    );
                })
                .toList();

        return new PurchaseOrderResponse(
                po.getId(),
                po.getPoNumber(),
                po.getSupplierId(),
                supplier.name(),
                po.getWarehouseId(),
                warehouse.name(),
                po.getOrderDate(),
                po.getExpectedDate(),
                po.getStatus(),
                po.getTotalAmount(),
                po.getNotes(),
                po.getSubmittedBy(),
                po.getSubmittedAt(),
                po.getApprovedBy(),
                po.getApprovedAt(),
                po.getRejectionReason(),
                po.getCreatedBy(),
                po.getCreatedAt(),
                po.getUpdatedAt(),
                po.getVersion(),
                itemResponses
        );
    }
}
