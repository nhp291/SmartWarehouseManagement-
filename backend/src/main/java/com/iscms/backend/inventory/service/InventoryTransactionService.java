package com.iscms.backend.inventory.service;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface InventoryTransactionService {

    void recordInbound(InboundCommand command);

    void recordOutbound(OutboundCommand command);

    void recordAdjustment(AdjustmentCommand command);

    void reserveStock(ReserveCommand command);

    void releaseReservation(ReleaseCommand command);

    void markTransferOut(TransferOutCommand command);

    void receiveTransferIn(TransferInCommand command);

    record InboundCommand(
            Long productId,
            Long warehouseId,
            Long locationId,
            String lotNumber,
            LocalDate expiryDate,
            BigDecimal quantity,
            BigDecimal unitCost,
            String referenceType,
            Long referenceId,
            Long referenceLineId,
            String referenceCode,
            String reason,
            String performedBy
    ) {}

    record OutboundCommand(
            Long productId,
            Long warehouseId,
            Long locationId,
            String lotNumber,
            BigDecimal quantity,
            boolean consumeReservation,
            String referenceType,
            Long referenceId,
            Long referenceLineId,
            String referenceCode,
            String reason,
            String performedBy
    ) {}

    record AdjustmentCommand(
            Long productId,
            Long warehouseId,
            Long locationId,
            String lotNumber,
            BigDecimal quantityDelta,
            BigDecimal unitCost,
            String referenceType,
            Long referenceId,
            Long referenceLineId,
            String referenceCode,
            String reason,
            String performedBy
    ) {}

    record ReserveCommand(
            Long productId,
            Long warehouseId,
            BigDecimal quantity
    ) {}

    record ReleaseCommand(
            Long productId,
            Long warehouseId,
            BigDecimal quantity
    ) {}

    record TransferOutCommand(
            Long productId,
            Long sourceWarehouseId,
            Long sourceLocationId,
            Long destWarehouseId,
            String lotNumber,
            BigDecimal quantity,
            Long transferId,
            Long transferLineId,
            String transferCode,
            String performedBy
    ) {}

    record TransferInCommand(
            Long productId,
            Long destWarehouseId,
            Long destLocationId,
            String lotNumber,
            LocalDate expiryDate,
            BigDecimal receivedQuantity,
            BigDecimal lostOrDamagedQuantity,
            Long transferId,
            Long transferLineId,
            String transferCode,
            String performedBy
    ) {}
}
