package com.iscms.backend.inventory.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.inventory.entity.MovementType;
import com.iscms.backend.inventory.entity.StockBalance;
import com.iscms.backend.inventory.entity.StockMovement;
import com.iscms.backend.inventory.event.LowStockAlertEvent;
import com.iscms.backend.inventory.repository.StockBalanceRepository;
import com.iscms.backend.inventory.repository.StockMovementRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InventoryTransactionServiceImpl implements InventoryTransactionService {

    private final StockBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recordInbound(InboundCommand cmd) {
        validatePositive(cmd.quantity(), "Inbound quantity must be > 0");
        checkIdempotency(cmd.referenceType(), cmd.referenceId(), cmd.referenceLineId(), MovementType.INBOUND_RECEIPT);
        var product = masterDataQueryService.getActiveProduct(cmd.productId());
        warehouseQueryService.getActiveWarehouse(cmd.warehouseId());
        if (cmd.locationId() != null) {
            warehouseQueryService.getActiveLocation(cmd.warehouseId(), cmd.locationId());
        }

        StockBalance balance = lockOrCreateBalance(
                cmd.productId(), cmd.warehouseId(), cmd.locationId(), cmd.lotNumber(), cmd.expiryDate(), cmd.performedBy()
        );
        BigDecimal before = balance.getQuantityOnHand();
        BigDecimal after = before.add(cmd.quantity());
        BigDecimal unitCost = cmd.unitCost() != null ? cmd.unitCost() : product.purchasePrice();

        BigDecimal newAvgCost = computeWeightedAvgCost(before, balance.getAverageUnitCost(), cmd.quantity(), unitCost);
        balance.setQuantityOnHand(after);
        balance.setAverageUnitCost(newAvgCost);
        if (cmd.expiryDate() != null) {
            balance.setExpiryDate(cmd.expiryDate());
        }
        Instant now = Instant.now();
        balance.setLastMovementAt(now);
        balanceRepository.save(balance);

        saveMovement(
                cmd.productId(), cmd.warehouseId(), cmd.locationId(), MovementType.INBOUND_RECEIPT,
                cmd.referenceType(), cmd.referenceId(), cmd.referenceLineId(), cmd.referenceCode(),
                cmd.lotNumber(), cmd.expiryDate(), cmd.quantity(), unitCost, before, after,
                cmd.reason(), cmd.performedBy(), now
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recordOutbound(OutboundCommand cmd) {
        validatePositive(cmd.quantity(), "Outbound quantity must be > 0");
        checkIdempotency(cmd.referenceType(), cmd.referenceId(), cmd.referenceLineId(), MovementType.OUTBOUND_ISSUE);
        var product = masterDataQueryService.getProduct(cmd.productId());
        warehouseQueryService.getActiveWarehouse(cmd.warehouseId());

        deductStock(
                cmd.productId(),
                cmd.warehouseId(),
                cmd.locationId(),
                cmd.lotNumber(),
                cmd.quantity(),
                cmd.consumeReservation(),
                MovementType.OUTBOUND_ISSUE,
                cmd.referenceType(),
                cmd.referenceId(),
                cmd.referenceLineId(),
                cmd.referenceCode(),
                cmd.reason(),
                cmd.performedBy(),
                product
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recordAdjustment(AdjustmentCommand cmd) {
        if (cmd.quantityDelta() == null || cmd.quantityDelta().compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessException("Adjustment delta must not be zero");
        }
        MovementType type = cmd.quantityDelta().compareTo(BigDecimal.ZERO) > 0
                ? MovementType.ADJUSTMENT_IN
                : MovementType.ADJUSTMENT_OUT;
        checkIdempotency(cmd.referenceType(), cmd.referenceId(), cmd.referenceLineId(), type);

        var product = masterDataQueryService.getProduct(cmd.productId());
        warehouseQueryService.getActiveWarehouse(cmd.warehouseId());
        if (cmd.locationId() != null) {
            warehouseQueryService.getActiveLocation(cmd.warehouseId(), cmd.locationId());
        }

        if (type == MovementType.ADJUSTMENT_IN) {
            BigDecimal qty = cmd.quantityDelta();
            StockBalance balance = lockOrCreateBalance(
                    cmd.productId(), cmd.warehouseId(), cmd.locationId(), cmd.lotNumber(), null, cmd.performedBy()
            );
            BigDecimal before = balance.getQuantityOnHand();
            BigDecimal after = before.add(qty);
            BigDecimal cost = cmd.unitCost() != null ? cmd.unitCost() : product.purchasePrice();
            balance.setAverageUnitCost(computeWeightedAvgCost(before, balance.getAverageUnitCost(), qty, cost));
            balance.setQuantityOnHand(after);
            Instant now = Instant.now();
            balance.setLastMovementAt(now);
            balanceRepository.save(balance);

            saveMovement(
                    cmd.productId(), cmd.warehouseId(), cmd.locationId(), MovementType.ADJUSTMENT_IN,
                    cmd.referenceType(), cmd.referenceId(), cmd.referenceLineId(), cmd.referenceCode(),
                    cmd.lotNumber(), null, qty, cost, before, after,
                    cmd.reason(), cmd.performedBy(), now
            );
        } else {
            deductStock(
                    cmd.productId(),
                    cmd.warehouseId(),
                    cmd.locationId(),
                    cmd.lotNumber(),
                    cmd.quantityDelta().abs(),
                    false,
                    MovementType.ADJUSTMENT_OUT,
                    cmd.referenceType(),
                    cmd.referenceId(),
                    cmd.referenceLineId(),
                    cmd.referenceCode(),
                    cmd.reason(),
                    cmd.performedBy(),
                    product
            );
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reserveStock(ReserveCommand cmd) {
        validatePositive(cmd.quantity(), "Reserve quantity must be > 0");
        List<StockBalance> balances = balanceRepository.findByProductAndWarehouseForUpdate(cmd.productId(), cmd.warehouseId());
        BigDecimal totalAvailable = balances.stream()
                .map(StockBalance::getQuantityAvailable)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAvailable.compareTo(cmd.quantity()) < 0) {
            throw new BusinessException("Insufficient available stock to reserve for product " + cmd.productId()
                    + " in warehouse " + cmd.warehouseId()
                    + " (available: " + totalAvailable + ", requested: " + cmd.quantity() + ")");
        }

        BigDecimal remaining = cmd.quantity();
        for (StockBalance sb : sortedFefo(balances)) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal avail = sb.getQuantityAvailable();
            if (avail.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal toReserve = avail.min(remaining);
            sb.setQuantityReserved(sb.getQuantityReserved().add(toReserve));
            balanceRepository.save(sb);
            remaining = remaining.subtract(toReserve);
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void releaseReservation(ReleaseCommand cmd) {
        validatePositive(cmd.quantity(), "Release quantity must be > 0");
        List<StockBalance> balances = balanceRepository.findByProductAndWarehouseForUpdate(cmd.productId(), cmd.warehouseId());
        BigDecimal remaining = cmd.quantity();
        for (StockBalance sb : balances) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal reserved = sb.getQuantityReserved();
            if (reserved.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal toRelease = reserved.min(remaining);
            sb.setQuantityReserved(reserved.subtract(toRelease));
            balanceRepository.save(sb);
            remaining = remaining.subtract(toRelease);
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markTransferOut(TransferOutCommand cmd) {
        validatePositive(cmd.quantity(), "Transfer quantity must be > 0");
        if (cmd.sourceWarehouseId().equals(cmd.destWarehouseId())) {
            throw new BusinessException("Source and destination warehouses must be different");
        }
        checkIdempotency("STOCK_TRANSFER", cmd.transferId(), cmd.transferLineId(), MovementType.TRANSFER_OUT);

        var product = masterDataQueryService.getProduct(cmd.productId());
        warehouseQueryService.getActiveWarehouse(cmd.sourceWarehouseId());
        warehouseQueryService.getActiveWarehouse(cmd.destWarehouseId());

        deductStock(
                cmd.productId(),
                cmd.sourceWarehouseId(),
                cmd.sourceLocationId(),
                cmd.lotNumber(),
                cmd.quantity(),
                false,
                MovementType.TRANSFER_OUT,
                "STOCK_TRANSFER",
                cmd.transferId(),
                cmd.transferLineId(),
                cmd.transferCode(),
                "Transfer out to warehouse " + cmd.destWarehouseId(),
                cmd.performedBy(),
                product
        );

        // Track in-transit stock separately on destination warehouse (not added to onHand yet)
        StockBalance destTransit = lockOrCreateBalance(
                cmd.productId(), cmd.destWarehouseId(), null, cmd.lotNumber(), null, cmd.performedBy()
        );
        destTransit.setQuantityInTransit(destTransit.getQuantityInTransit().add(cmd.quantity()));
        if (destTransit.getAverageUnitCost().compareTo(BigDecimal.ZERO) == 0) {
            destTransit.setAverageUnitCost(product.purchasePrice());
        }
        balanceRepository.save(destTransit);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void receiveTransferIn(TransferInCommand cmd) {
        BigDecimal received = cmd.receivedQuantity() != null ? cmd.receivedQuantity() : BigDecimal.ZERO;
        BigDecimal lostOrDamaged = cmd.lostOrDamagedQuantity() != null ? cmd.lostOrDamagedQuantity() : BigDecimal.ZERO;
        if (received.compareTo(BigDecimal.ZERO) < 0 || lostOrDamaged.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Received and lost/damaged quantities must be >= 0");
        }
        BigDecimal totalCleared = received.add(lostOrDamaged);
        validatePositive(totalCleared, "Total received/damaged quantity must be > 0");

        if (received.compareTo(BigDecimal.ZERO) > 0) {
            checkIdempotency("STOCK_TRANSFER", cmd.transferId(), cmd.transferLineId(), MovementType.TRANSFER_IN);
        }

        var product = masterDataQueryService.getProduct(cmd.productId());
        warehouseQueryService.getActiveWarehouse(cmd.destWarehouseId());
        if (cmd.destLocationId() != null) {
            warehouseQueryService.getActiveLocation(cmd.destWarehouseId(), cmd.destLocationId());
        }

        String transitKey = StockBalance.buildKey(cmd.productId(), cmd.destWarehouseId(), null, cmd.lotNumber());
        StockBalance transitBalance = balanceRepository.findByBalanceKeyForUpdate(transitKey)
                .orElseThrow(() -> new BusinessException("No in-transit stock record found for transfer"));
        if (transitBalance.getQuantityInTransit().compareTo(totalCleared) < 0) {
            throw new BusinessException("Received + damaged quantity exceeds in-transit quantity");
        }
        BigDecimal transitUnitCost = transitBalance.getAverageUnitCost().compareTo(BigDecimal.ZERO) > 0
                ? transitBalance.getAverageUnitCost()
                : product.purchasePrice();
        transitBalance.setQuantityInTransit(transitBalance.getQuantityInTransit().subtract(totalCleared));
        balanceRepository.save(transitBalance);

        if (received.compareTo(BigDecimal.ZERO) > 0) {
            StockBalance destBalance = lockOrCreateBalance(
                    cmd.productId(), cmd.destWarehouseId(), cmd.destLocationId(), cmd.lotNumber(), cmd.expiryDate(), cmd.performedBy()
            );
            BigDecimal before = destBalance.getQuantityOnHand();
            BigDecimal after = before.add(received);
            destBalance.setQuantityOnHand(after);
            destBalance.setAverageUnitCost(computeWeightedAvgCost(before, destBalance.getAverageUnitCost(), received, transitUnitCost));
            Instant now = Instant.now();
            destBalance.setLastMovementAt(now);
            balanceRepository.save(destBalance);

            saveMovement(
                    cmd.productId(), cmd.destWarehouseId(), cmd.destLocationId(), MovementType.TRANSFER_IN,
                    "STOCK_TRANSFER", cmd.transferId(), cmd.transferLineId(), cmd.transferCode(),
                    cmd.lotNumber(), cmd.expiryDate(), received, transitUnitCost, before, after,
                    "Transfer received" + (lostOrDamaged.compareTo(BigDecimal.ZERO) > 0 ? " (damaged/shortage: " + lostOrDamaged + ")" : ""),
                    cmd.performedBy(), now
            );
        }
    }

    private void deductStock(
            Long productId,
            Long warehouseId,
            Long locationId,
            String lotNumber,
            BigDecimal qtyToDeduct,
            boolean consumeReservation,
            MovementType movementType,
            String referenceType,
            Long referenceId,
            Long referenceLineId,
            String referenceCode,
            String reason,
            String performedBy,
            MasterDataQueryService.ProductSummary product
    ) {
        List<StockBalance> candidates;
        if (locationId != null || (lotNumber != null && !lotNumber.isBlank())) {
            String key = StockBalance.buildKey(productId, warehouseId, locationId, lotNumber);
            candidates = balanceRepository.findByBalanceKeyForUpdate(key).map(List::of).orElse(List.of());
        } else {
            candidates = sortedFefo(balanceRepository.findByProductAndWarehouseForUpdate(productId, warehouseId));
        }

        BigDecimal usable = candidates.stream()
                .map(sb -> consumeReservation ? sb.getQuantityOnHand() : sb.getQuantityAvailable())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (usable.compareTo(qtyToDeduct) < 0) {
            throw new BusinessException("Insufficient stock for product '" + product.sku()
                    + "' in warehouse " + warehouseId + " (available: " + usable + ", requested: " + qtyToDeduct + ")");
        }

        if (consumeReservation) {
            BigDecimal totalReserved = candidates.stream()
                    .map(StockBalance::getQuantityReserved)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (totalReserved.compareTo(qtyToDeduct) < 0) {
                throw new BusinessException("Insufficient reserved stock for product '" + product.sku() + "'");
            }
        }

        BigDecimal remaining = qtyToDeduct;
        Instant now = Instant.now();
        boolean firstLineSaved = false;
        for (StockBalance sb : candidates) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal maxFromRow = consumeReservation
                    ? sb.getQuantityOnHand().min(sb.getQuantityReserved())
                    : sb.getQuantityAvailable();
            if (maxFromRow.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal take = maxFromRow.min(remaining);
            BigDecimal before = sb.getQuantityOnHand();
            BigDecimal after = before.subtract(take);

            sb.setQuantityOnHand(after);
            if (consumeReservation) {
                sb.setQuantityReserved(sb.getQuantityReserved().subtract(take));
            }
            sb.setLastMovementAt(now);
            balanceRepository.save(sb);

            Long idempLineId = !firstLineSaved ? referenceLineId : null;
            firstLineSaved = true;

            saveMovement(
                    productId, warehouseId, sb.getLocationId(), movementType,
                    referenceType, referenceId, idempLineId, referenceCode,
                    sb.getLotNumber(), sb.getExpiryDate(), take.negate(), sb.getAverageUnitCost(),
                    before, after, reason, performedBy, now
            );
            remaining = remaining.subtract(take);
        }

        checkAndPublishLowStock(product, warehouseId);
    }

    private void checkAndPublishLowStock(MasterDataQueryService.ProductSummary product, Long warehouseId) {
        if (product.minStockLevel() == null || product.minStockLevel().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal currentWhQty = balanceRepository.findByProductId(product.id()).stream()
                .filter(b -> b.getWarehouseId().equals(warehouseId))
                .map(StockBalance::getQuantityOnHand)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (currentWhQty.compareTo(product.minStockLevel()) <= 0) {
            eventPublisher.publishEvent(new LowStockAlertEvent(
                    product.id(), product.sku(), product.name(), warehouseId, currentWhQty, product.minStockLevel()
            ));
        }
    }

    private StockBalance lockOrCreateBalance(
            Long productId,
            Long warehouseId,
            Long locationId,
            String lotNumber,
            LocalDate expiryDate,
            String actor
    ) {
        String normalizedLot = lotNumber == null ? "" : lotNumber.trim();
        String key = StockBalance.buildKey(productId, warehouseId, locationId, normalizedLot);
        balanceRepository.ensureBalanceRowExists(
                key, productId, warehouseId, locationId, normalizedLot, expiryDate,
                actor != null ? actor : "system"
        );
        return balanceRepository.findByBalanceKeyForUpdate(key)
                .orElseThrow(() -> new IllegalStateException("Failed to lock stock balance row for key " + key));
    }

    private void saveMovement(
            Long productId,
            Long warehouseId,
            Long locationId,
            MovementType movementType,
            String referenceType,
            Long referenceId,
            Long referenceLineId,
            String referenceCode,
            String lotNumber,
            LocalDate expiryDate,
            BigDecimal quantityDelta,
            BigDecimal unitCost,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter,
            String reason,
            String performedBy,
            Instant now
    ) {
        String code = "MOV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase();
        StockMovement movement = StockMovement.builder()
                .movementCode(code)
                .productId(productId)
                .warehouseId(warehouseId)
                .locationId(locationId)
                .movementType(movementType)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .referenceLineId(referenceLineId)
                .referenceCode(referenceCode)
                .lotNumber(lotNumber != null && !lotNumber.isBlank() ? lotNumber.trim() : null)
                .expiryDate(expiryDate)
                .quantityDelta(quantityDelta)
                .unitCost(unitCost != null ? unitCost : BigDecimal.ZERO)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .reason(reason)
                .performedBy(performedBy != null ? performedBy : "system")
                .movementAt(now)
                .createdAt(now)
                .build();
        movementRepository.save(movement);
    }

    private void checkIdempotency(String refType, Long refId, Long refLineId, MovementType type) {
        if (refLineId != null && movementRepository.existsByReferenceTypeAndReferenceIdAndReferenceLineIdAndMovementType(
                refType, refId, refLineId, type)) {
            throw new ConflictException("Inventory movement already recorded for " + refType + " #" + refId + " line " + refLineId);
        }
    }

    private void validatePositive(BigDecimal qty, String message) {
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(message);
        }
    }

    private BigDecimal computeWeightedAvgCost(
            BigDecimal existingQty,
            BigDecimal existingAvgCost,
            BigDecimal incomingQty,
            BigDecimal incomingCost
    ) {
        if (incomingCost == null) {
            return existingAvgCost;
        }
        BigDecimal totalQty = existingQty.add(incomingQty);
        if (totalQty.compareTo(BigDecimal.ZERO) <= 0) {
            return incomingCost;
        }
        BigDecimal totalValue = existingQty.multiply(existingAvgCost).add(incomingQty.multiply(incomingCost));
        return totalValue.divide(totalQty, 2, RoundingMode.HALF_UP);
    }

    private List<StockBalance> sortedFefo(List<StockBalance> balances) {
        return balances.stream()
                .sorted(Comparator
                        .comparing(StockBalance::getExpiryDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(StockBalance::getId))
                .toList();
    }
}
