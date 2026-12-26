package com.iscms.backend.purchase.receipt.service;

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
import com.iscms.backend.purchase.order.entity.PurchaseOrder;
import com.iscms.backend.purchase.order.entity.PurchaseOrderItem;
import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;
import com.iscms.backend.purchase.order.repository.PurchaseOrderRepository;
import com.iscms.backend.purchase.receipt.dto.CreateGoodsReceiptRequest;
import com.iscms.backend.purchase.receipt.dto.GoodsReceiptResponse;
import com.iscms.backend.purchase.receipt.entity.GoodsReceipt;
import com.iscms.backend.purchase.receipt.entity.GoodsReceiptItem;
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
public class GoodsReceiptService {

    private final GoodsReceiptRepository receiptRepository;
    private final PurchaseOrderRepository poRepository;
    private final InventoryTransactionService inventoryTransactionService;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<GoodsReceiptResponse> list(
            String keyword,
            Long purchaseOrderId,
            Long warehouseId,
            Long supplierId,
            GoodsReceiptStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        if (warehouseId != null) {
            warehouseScopeService.assertCanAccessWarehouse(actor, warehouseId);
        }
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<GoodsReceipt> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("receiptNumber")));
            }
            if (purchaseOrderId != null) {
                predicates.add(cb.equal(root.get("purchaseOrderId"), purchaseOrderId));
            }
            if (warehouseId != null) {
                predicates.add(cb.equal(root.get("warehouseId"), warehouseId));
            } else if (!restrictedWh.isEmpty()) {
                predicates.add(root.get("warehouseId").in(restrictedWh));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (supplierId != null) {
                var sub = query.subquery(Long.class);
                var poRoot = sub.from(PurchaseOrder.class);
                sub.select(poRoot.get("id")).where(cb.equal(poRoot.get("supplierId"), supplierId));
                predicates.add(root.get("purchaseOrderId").in(sub));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<GoodsReceipt> page = receiptRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(gr -> toResponse(receiptRepository.findWithItemsById(gr.getId()).orElse(gr))));
    }

    @Transactional(readOnly = true)
    public GoodsReceiptResponse get(Long id, UserPrincipal actor) {
        GoodsReceipt gr = receiptRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gr.getWarehouseId());
        return toResponse(gr);
    }

    @Transactional
    public GoodsReceiptResponse create(CreateGoodsReceiptRequest request, UserPrincipal actor) {
        PurchaseOrder po = poRepository.findWithItemsById(request.purchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + request.purchaseOrderId()));

        warehouseScopeService.assertCanAccessWarehouse(actor, po.getWarehouseId());
        if (po.getStatus() != PurchaseOrderStatus.APPROVED && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new BusinessException("Only APPROVED or PARTIALLY_RECEIVED purchase orders can be received");
        }

        Map<Long, PurchaseOrderItem> poItemMap = po.getItems().stream()
                .collect(Collectors.toMap(PurchaseOrderItem::getId, Function.identity()));

        Map<Long, BigDecimal> requestedPerPoItem = new java.util.HashMap<>();
        List<GoodsReceiptItem> items = new ArrayList<>();
        for (CreateGoodsReceiptRequest.GoodsReceiptItemRequest itemReq : request.items()) {
            PurchaseOrderItem poItem = poItemMap.get(itemReq.poItemId());
            if (poItem == null) {
                throw new ResourceNotFoundException("PO item " + itemReq.poItemId() + " does not belong to PO " + po.getPoNumber());
            }
            if (itemReq.locationId() != null) {
                warehouseQueryService.getActiveLocation(po.getWarehouseId(), itemReq.locationId());
            }
            BigDecimal shortage = itemReq.shortageQuantity() != null ? itemReq.shortageQuantity() : BigDecimal.ZERO;
            BigDecimal damaged = itemReq.damagedQuantity() != null ? itemReq.damagedQuantity() : BigDecimal.ZERO;
            if (itemReq.receivedQuantity().add(shortage).add(damaged).compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Receipt line for PO item " + poItem.getId()
                        + " must have received, shortage, or damaged quantity > 0");
            }
            BigDecimal remaining = poItem.getRemainingQuantity();
            BigDecimal cumulative = requestedPerPoItem.merge(poItem.getId(), itemReq.receivedQuantity(), BigDecimal::add);
            if (cumulative.compareTo(remaining) > 0) {
                throw new BusinessException("Received quantity (" + cumulative
                        + ") exceeds remaining quantity (" + remaining + ") for PO item " + poItem.getId());
            }

            GoodsReceiptItem grItem = new GoodsReceiptItem();
            grItem.setPoItemId(poItem.getId());
            grItem.setProductId(poItem.getProductId());
            grItem.setLocationId(itemReq.locationId());
            grItem.setLotNumber(StringUtils.hasText(itemReq.lotNumber()) ? itemReq.lotNumber().trim() : null);
            grItem.setExpiryDate(itemReq.expiryDate());
            grItem.setExpectedQuantity(remaining);
            grItem.setReceivedQuantity(itemReq.receivedQuantity());
            grItem.setShortageQuantity(shortage);
            grItem.setDamagedQuantity(damaged);
            grItem.setUnitCost(poItem.getUnitPrice());
            grItem.setConditionNotes(StringUtils.hasText(itemReq.conditionNotes()) ? itemReq.conditionNotes().trim() : null);
            items.add(grItem);
        }

        GoodsReceipt gr = new GoodsReceipt();
        gr.setReceiptNumber("GR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        gr.setPurchaseOrderId(po.getId());
        gr.setWarehouseId(po.getWarehouseId());
        gr.setStatus(GoodsReceiptStatus.DRAFT);
        gr.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        gr.setReceivedBy(actor.getUsername());
        gr.replaceItems(items);

        GoodsReceipt saved = receiptRepository.save(gr);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.RECEIPT_CREATE, actor.getId(), actor.getUsername(), "GOODS_RECEIPT",
                String.valueOf(saved.getId()), "Created goods receipt " + saved.getReceiptNumber() + " for PO " + po.getPoNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public GoodsReceiptResponse submit(Long id, UserPrincipal actor) {
        GoodsReceipt gr = receiptRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gr.getWarehouseId());
        if (gr.getStatus() != GoodsReceiptStatus.DRAFT) {
            throw new BusinessException("Only DRAFT goods receipts can be submitted");
        }
        gr.setStatus(GoodsReceiptStatus.PENDING);
        gr.setSubmittedBy(actor.getUsername());
        gr.setSubmittedAt(Instant.now());
        GoodsReceipt saved = receiptRepository.save(gr);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.RECEIPT_SUBMIT, actor.getId(), actor.getUsername(), "GOODS_RECEIPT",
                String.valueOf(saved.getId()), "Submitted goods receipt " + saved.getReceiptNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public GoodsReceiptResponse confirm(Long id, UserPrincipal actor) {
        GoodsReceipt gr = receiptRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gr.getWarehouseId());

        if (gr.getStatus() == GoodsReceiptStatus.CONFIRMED) {
            throw new ConflictException("Goods receipt " + gr.getReceiptNumber() + " has already been confirmed");
        }
        if (gr.getStatus() == GoodsReceiptStatus.CANCELLED) {
            throw new BusinessException("Cancelled goods receipt cannot be confirmed");
        }

        PurchaseOrder po = poRepository.findByIdForUpdate(gr.getPurchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found with id: " + gr.getPurchaseOrderId()));
        if (po.getStatus() != PurchaseOrderStatus.APPROVED && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new BusinessException("Purchase order " + po.getPoNumber() + " is not open for receiving");
        }

        Map<Long, PurchaseOrderItem> poItemMap = po.getItems().stream()
                .collect(Collectors.toMap(PurchaseOrderItem::getId, Function.identity()));

        for (GoodsReceiptItem grItem : gr.getItems()) {
            PurchaseOrderItem poItem = poItemMap.get(grItem.getPoItemId());
            if (poItem == null) {
                throw new BusinessException("Invalid PO item reference " + grItem.getPoItemId());
            }
            BigDecimal remaining = poItem.getRemainingQuantity();
            if (grItem.getReceivedQuantity().compareTo(remaining) > 0) {
                throw new BusinessException("Cannot confirm receipt: received quantity (" + grItem.getReceivedQuantity()
                        + ") exceeds remaining quantity (" + remaining + ") for PO item " + poItem.getId());
            }

            if (grItem.getReceivedQuantity().compareTo(BigDecimal.ZERO) > 0) {
                poItem.setReceivedQuantity(poItem.getReceivedQuantity().add(grItem.getReceivedQuantity()));
                inventoryTransactionService.recordInbound(new InventoryTransactionService.InboundCommand(
                        grItem.getProductId(),
                        gr.getWarehouseId(),
                        grItem.getLocationId(),
                        grItem.getLotNumber(),
                        grItem.getExpiryDate(),
                        grItem.getReceivedQuantity(),
                        grItem.getUnitCost(),
                        "GOODS_RECEIPT",
                        gr.getId(),
                        grItem.getId(),
                        gr.getReceiptNumber(),
                        "Inbound from PO " + po.getPoNumber(),
                        actor.getUsername()
                ));
            }
        }

        boolean allReceived = po.getItems().stream()
                .allMatch(i -> i.getReceivedQuantity().compareTo(i.getOrderedQuantity()) >= 0);
        po.setStatus(allReceived ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIALLY_RECEIVED);
        poRepository.save(po);

        gr.setStatus(GoodsReceiptStatus.CONFIRMED);
        gr.setConfirmedBy(actor.getUsername());
        gr.setConfirmedAt(Instant.now());
        GoodsReceipt saved = receiptRepository.save(gr);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.RECEIPT_CONFIRM, actor.getId(), actor.getUsername(), "GOODS_RECEIPT",
                String.valueOf(saved.getId()), "Confirmed goods receipt " + saved.getReceiptNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Goods Receipt Confirmed",
                "Receipt " + saved.getReceiptNumber() + " for PO " + po.getPoNumber() + " confirmed.",
                "RECEIPT", "GOODS_RECEIPT", saved.getId(), Set.of("PURCHASING_STAFF", "MANAGER")
        ));
        return toResponse(saved);
    }

    @Transactional
    public GoodsReceiptResponse cancel(Long id, UserPrincipal actor) {
        GoodsReceipt gr = receiptRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods receipt not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, gr.getWarehouseId());
        if (gr.getStatus() == GoodsReceiptStatus.CONFIRMED) {
            throw new BusinessException("Confirmed goods receipt cannot be cancelled");
        }
        gr.setStatus(GoodsReceiptStatus.CANCELLED);
        GoodsReceipt saved = receiptRepository.save(gr);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.RECEIPT_CANCEL, actor.getId(), actor.getUsername(), "GOODS_RECEIPT",
                String.valueOf(saved.getId()), "Cancelled goods receipt " + saved.getReceiptNumber()
        ));
        return toResponse(saved);
    }

    private GoodsReceiptResponse toResponse(GoodsReceipt gr) {
        PurchaseOrder po = poRepository.findById(gr.getPurchaseOrderId()).orElse(null);
        var wh = warehouseQueryService.getWarehouse(gr.getWarehouseId());
        Set<Long> prodIds = gr.getItems().stream().map(GoodsReceiptItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<GoodsReceiptResponse.GoodsReceiptItemResponse> items = gr.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new GoodsReceiptResponse.GoodsReceiptItemResponse(
                            i.getId(), i.getPoItemId(), i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getLocationId(), i.getLotNumber(), i.getExpiryDate(),
                            i.getExpectedQuantity(), i.getReceivedQuantity(),
                            i.getShortageQuantity(), i.getDamagedQuantity(),
                            i.getUnitCost(), i.getConditionNotes()
                    );
                })
                .toList();

        return new GoodsReceiptResponse(
                gr.getId(),
                gr.getReceiptNumber(),
                gr.getPurchaseOrderId(),
                po != null ? po.getPoNumber() : null,
                gr.getWarehouseId(),
                wh.name(),
                gr.getStatus(),
                gr.getNotes(),
                gr.getReceivedBy(),
                gr.getSubmittedBy(),
                gr.getSubmittedAt(),
                gr.getConfirmedBy(),
                gr.getConfirmedAt(),
                gr.getCreatedBy(),
                gr.getCreatedAt(),
                gr.getVersion(),
                items
        );
    }
}
