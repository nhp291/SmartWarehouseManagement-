package com.iscms.backend.inventory.transfer.service;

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
import com.iscms.backend.inventory.transfer.dto.CreateStockTransferRequest;
import com.iscms.backend.inventory.transfer.dto.ReceiveStockTransferRequest;
import com.iscms.backend.inventory.transfer.dto.StockTransferResponse;
import com.iscms.backend.inventory.transfer.entity.StockTransfer;
import com.iscms.backend.inventory.transfer.entity.StockTransferItem;
import com.iscms.backend.inventory.transfer.entity.StockTransferStatus;
import com.iscms.backend.inventory.transfer.repository.StockTransferRepository;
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
public class StockTransferService {

    private final StockTransferRepository transferRepository;
    private final InventoryQueryService inventoryQueryService;
    private final InventoryTransactionService inventoryTransactionService;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<StockTransferResponse> list(
            String keyword,
            Long sourceWarehouseId,
            Long destWarehouseId,
            StockTransferStatus status,
            UserPrincipal actor,
            Pageable pageable
    ) {
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        Specification<StockTransfer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                predicates.add(SearchCriteriaUtils.fulltext1OrPrefix(cb, keyword, root.get("transferNumber")));
            }
            if (sourceWarehouseId != null) {
                predicates.add(cb.equal(root.get("sourceWarehouseId"), sourceWarehouseId));
            }
            if (destWarehouseId != null) {
                predicates.add(cb.equal(root.get("destWarehouseId"), destWarehouseId));
            }
            if (!restrictedWh.isEmpty()) {
                predicates.add(cb.or(
                        root.get("sourceWarehouseId").in(restrictedWh),
                        root.get("destWarehouseId").in(restrictedWh)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<StockTransfer> page = transferRepository.findAll(spec, pageable);
        return PageResponse.from(page.map(t -> toResponse(transferRepository.findWithItemsById(t.getId()).orElse(t))));
    }

    @Transactional(readOnly = true)
    public StockTransferResponse get(Long id, UserPrincipal actor) {
        StockTransfer t = transferRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        assertCanViewTransfer(actor, t);
        return toResponse(t);
    }

    @Transactional
    public StockTransferResponse create(CreateStockTransferRequest request, UserPrincipal actor) {
        if (request.sourceWarehouseId().equals(request.destWarehouseId())) {
            throw new BusinessException("Source warehouse and destination warehouse must be different");
        }
        warehouseQueryService.getActiveWarehouse(request.sourceWarehouseId());
        warehouseQueryService.getActiveWarehouse(request.destWarehouseId());
        warehouseScopeService.assertCanAccessWarehouse(actor, request.sourceWarehouseId());

        List<StockTransferItem> items = new ArrayList<>();
        for (var reqItem : request.items()) {
            masterDataQueryService.getActiveProduct(reqItem.productId());
            if (reqItem.sourceLocationId() != null) {
                warehouseQueryService.getActiveLocation(request.sourceWarehouseId(), reqItem.sourceLocationId());
            }
            if (reqItem.destLocationId() != null) {
                warehouseQueryService.getActiveLocation(request.destWarehouseId(), reqItem.destLocationId());
            }
            StockTransferItem item = new StockTransferItem();
            item.setProductId(reqItem.productId());
            item.setSourceLocationId(reqItem.sourceLocationId());
            item.setDestLocationId(reqItem.destLocationId());
            item.setLotNumber(StringUtils.hasText(reqItem.lotNumber()) ? reqItem.lotNumber().trim() : null);
            item.setRequestedQuantity(reqItem.requestedQuantity());
            items.add(item);
        }

        StockTransfer transfer = new StockTransfer();
        transfer.setTransferNumber("TRF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        transfer.setSourceWarehouseId(request.sourceWarehouseId());
        transfer.setDestWarehouseId(request.destWarehouseId());
        transfer.setStatus(StockTransferStatus.DRAFT);
        transfer.setNotes(StringUtils.hasText(request.notes()) ? request.notes().trim() : null);
        transfer.replaceItems(items);

        StockTransfer saved = transferRepository.save(transfer);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_CREATE, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Created transfer " + saved.getTransferNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockTransferResponse submit(Long id, UserPrincipal actor) {
        StockTransfer t = transferRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, t.getSourceWarehouseId());
        if (t.getStatus() != StockTransferStatus.DRAFT) {
            throw new BusinessException("Only DRAFT stock transfers can be submitted");
        }
        for (StockTransferItem item : t.getItems()) {
            var avail = inventoryQueryService.getAvailability(item.getProductId(), t.getSourceWarehouseId(), actor);
            if (avail.available().compareTo(item.getRequestedQuantity()) < 0) {
                throw new BusinessException("Insufficient available stock in source warehouse for product " + item.getProductId());
            }
        }

        t.setStatus(StockTransferStatus.PENDING);
        t.setSubmittedBy(actor.getUsername());
        t.setSubmittedAt(Instant.now());
        StockTransfer saved = transferRepository.save(t);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_SUBMIT, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Submitted transfer " + saved.getTransferNumber()
        ));
        eventPublisher.publishEvent(WorkflowNotificationEvent.toRoles(
                "Stock Transfer Pending Approval",
                "Transfer " + saved.getTransferNumber() + " awaits approval.",
                "INVENTORY", "STOCK_TRANSFER", saved.getId(), Set.of("MANAGER", "ADMIN")
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockTransferResponse approve(Long id, UserPrincipal actor) {
        StockTransfer t = transferRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        assertCanViewTransfer(actor, t);
        if (t.getStatus() != StockTransferStatus.PENDING) {
            throw new BusinessException("Only PENDING stock transfers can be approved");
        }
        MakerCheckerValidator.assertDifferentActor(t.getCreatedBy(), actor.getUsername(), "stock transfer");
        if (t.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(t.getSubmittedBy(), actor.getUsername(), "stock transfer");
        }

        t.setStatus(StockTransferStatus.APPROVED);
        t.setApprovedBy(actor.getUsername());
        t.setApprovedAt(Instant.now());
        StockTransfer saved = transferRepository.save(t);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_APPROVE, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Approved transfer " + saved.getTransferNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockTransferResponse reject(Long id, String reason, UserPrincipal actor) {
        StockTransfer t = transferRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        assertCanViewTransfer(actor, t);
        if (t.getStatus() != StockTransferStatus.PENDING) {
            throw new BusinessException("Only PENDING stock transfers can be rejected");
        }
        MakerCheckerValidator.assertDifferentActor(t.getCreatedBy(), actor.getUsername(), "stock transfer");
        if (t.getSubmittedBy() != null) {
            MakerCheckerValidator.assertDifferentActor(t.getSubmittedBy(), actor.getUsername(), "stock transfer");
        }

        t.setStatus(StockTransferStatus.REJECTED);
        t.setRejectionReason(StringUtils.hasText(reason) ? reason.trim() : "Rejected");
        StockTransfer saved = transferRepository.save(t);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_REJECT, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Rejected transfer " + saved.getTransferNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockTransferResponse dispatch(Long id, UserPrincipal actor) {
        StockTransfer t = transferRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, t.getSourceWarehouseId());

        if (t.getStatus() == StockTransferStatus.IN_TRANSIT
                || t.getStatus() == StockTransferStatus.PARTIALLY_RECEIVED
                || t.getStatus() == StockTransferStatus.RECEIVED) {
            throw new ConflictException("Stock transfer " + t.getTransferNumber() + " has already been dispatched");
        }
        if (t.getStatus() != StockTransferStatus.APPROVED) {
            throw new BusinessException("Only APPROVED stock transfers can be dispatched");
        }

        for (StockTransferItem item : t.getItems()) {
            item.setShippedQuantity(item.getRequestedQuantity());
            inventoryTransactionService.markTransferOut(new InventoryTransactionService.TransferOutCommand(
                    item.getProductId(),
                    t.getSourceWarehouseId(),
                    item.getSourceLocationId(),
                    t.getDestWarehouseId(),
                    item.getLotNumber(),
                    item.getShippedQuantity(),
                    t.getId(),
                    item.getId(),
                    t.getTransferNumber(),
                    actor.getUsername()
            ));
        }

        t.setStatus(StockTransferStatus.IN_TRANSIT);
        t.setDispatchedBy(actor.getUsername());
        t.setDispatchedAt(Instant.now());
        StockTransfer saved = transferRepository.save(t);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_DISPATCH, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Dispatched transfer " + saved.getTransferNumber()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockTransferResponse receive(Long id, ReceiveStockTransferRequest request, UserPrincipal actor) {
        StockTransfer t = transferRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, t.getDestWarehouseId());

        if (t.getStatus() == StockTransferStatus.RECEIVED) {
            throw new ConflictException("Stock transfer " + t.getTransferNumber() + " has already been fully received");
        }
        if (t.getStatus() != StockTransferStatus.IN_TRANSIT && t.getStatus() != StockTransferStatus.PARTIALLY_RECEIVED) {
            throw new BusinessException("Stock transfer must be IN_TRANSIT or PARTIALLY_RECEIVED to receive");
        }

        Map<Long, StockTransferItem> itemMap = t.getItems().stream()
                .collect(Collectors.toMap(StockTransferItem::getId, Function.identity()));

        Map<Long, BigDecimal> clearingPerItem = new java.util.HashMap<>();
        for (var reqItem : request.items()) {
            StockTransferItem item = itemMap.get(reqItem.transferItemId());
            if (item == null) {
                throw new ResourceNotFoundException("Transfer item not found with id: " + reqItem.transferItemId());
            }
            BigDecimal rec = reqItem.receivedQuantity();
            BigDecimal dmg = reqItem.damagedQuantity() != null ? reqItem.damagedQuantity() : BigDecimal.ZERO;
            BigDecimal totalClearing = rec.add(dmg);
            if (totalClearing.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Received + damaged quantity must be > 0");
            }
            BigDecimal remaining = item.getRemainingToReceive();
            BigDecimal cumulative = clearingPerItem.merge(item.getId(), totalClearing, BigDecimal::add);
            if (cumulative.compareTo(remaining) > 0) {
                throw new BusinessException("Received + damaged quantity (" + cumulative
                        + ") exceeds remaining in-transit quantity (" + remaining + ")");
            }

            Long destLocId = reqItem.destLocationId() != null ? reqItem.destLocationId() : item.getDestLocationId();
            item.setReceivedQuantity(item.getReceivedQuantity().add(rec));
            item.setDamagedQuantity(item.getDamagedQuantity().add(dmg));

            // transferLineId passed as null so multiple partial receives on the same transfer item can each write a TRANSFER_IN ledger row
            inventoryTransactionService.receiveTransferIn(new InventoryTransactionService.TransferInCommand(
                    item.getProductId(),
                    t.getDestWarehouseId(),
                    destLocId,
                    item.getLotNumber(),
                    null,
                    rec,
                    dmg,
                    t.getId(),
                    null,
                    t.getTransferNumber(),
                    actor.getUsername()
            ));
        }

        boolean allAccounted = t.getItems().stream()
                .allMatch(i -> i.getRemainingToReceive().compareTo(BigDecimal.ZERO) <= 0);
        t.setStatus(allAccounted ? StockTransferStatus.RECEIVED : StockTransferStatus.PARTIALLY_RECEIVED);
        t.setReceivedBy(actor.getUsername());
        t.setReceivedAt(Instant.now());
        StockTransfer saved = transferRepository.save(t);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_RECEIVE, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Received transfer " + saved.getTransferNumber() + " -> " + saved.getStatus()
        ));
        return toResponse(saved);
    }

    @Transactional
    public StockTransferResponse cancel(Long id, UserPrincipal actor) {
        StockTransfer t = transferRepository.findWithItemsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock transfer not found with id: " + id));
        warehouseScopeService.assertCanAccessWarehouse(actor, t.getSourceWarehouseId());
        if (t.getStatus() != StockTransferStatus.DRAFT
                && t.getStatus() != StockTransferStatus.PENDING
                && t.getStatus() != StockTransferStatus.APPROVED) {
            throw new BusinessException("Stock transfer in status " + t.getStatus() + " cannot be cancelled");
        }
        t.setStatus(StockTransferStatus.CANCELLED);
        StockTransfer saved = transferRepository.save(t);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.TRANSFER_CANCEL, actor.getId(), actor.getUsername(), "STOCK_TRANSFER",
                String.valueOf(saved.getId()), "Cancelled transfer " + saved.getTransferNumber()
        ));
        return toResponse(saved);
    }

    private void assertCanViewTransfer(UserPrincipal actor, StockTransfer t) {
        List<Long> restricted = warehouseScopeService.getRestrictedWarehouseIds(actor);
        if (!restricted.isEmpty()
                && !restricted.contains(t.getSourceWarehouseId())
                && !restricted.contains(t.getDestWarehouseId())) {
            warehouseScopeService.assertCanAccessWarehouse(actor, t.getSourceWarehouseId());
        }
    }

    private StockTransferResponse toResponse(StockTransfer t) {
        var src = warehouseQueryService.getWarehouse(t.getSourceWarehouseId());
        var dst = warehouseQueryService.getWarehouse(t.getDestWarehouseId());
        Set<Long> prodIds = t.getItems().stream().map(StockTransferItem::getProductId).collect(Collectors.toSet());
        var products = masterDataQueryService.getProductsByIds(prodIds);

        List<StockTransferResponse.StockTransferItemResponse> items = t.getItems().stream()
                .map(i -> {
                    var p = products.get(i.getProductId());
                    return new StockTransferResponse.StockTransferItemResponse(
                            i.getId(), i.getProductId(),
                            p != null ? p.sku() : null,
                            p != null ? p.name() : null,
                            i.getSourceLocationId(), i.getDestLocationId(), i.getLotNumber(),
                            i.getRequestedQuantity(), i.getShippedQuantity(),
                            i.getReceivedQuantity(), i.getDamagedQuantity(), i.getRemainingToReceive()
                    );
                })
                .toList();

        return new StockTransferResponse(
                t.getId(), t.getTransferNumber(),
                t.getSourceWarehouseId(), src.name(),
                t.getDestWarehouseId(), dst.name(),
                t.getStatus(), t.getNotes(),
                t.getSubmittedBy(), t.getSubmittedAt(),
                t.getApprovedBy(), t.getApprovedAt(), t.getRejectionReason(),
                t.getDispatchedBy(), t.getDispatchedAt(),
                t.getReceivedBy(), t.getReceivedAt(),
                t.getCreatedBy(), t.getCreatedAt(), t.getVersion(), items
        );
    }
}
