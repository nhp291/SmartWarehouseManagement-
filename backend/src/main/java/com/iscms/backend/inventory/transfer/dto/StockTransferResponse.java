package com.iscms.backend.inventory.transfer.dto;

import com.iscms.backend.inventory.transfer.entity.StockTransferStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record StockTransferResponse(
        Long id,
        String transferNumber,
        Long sourceWarehouseId,
        String sourceWarehouseName,
        Long destWarehouseId,
        String destWarehouseName,
        StockTransferStatus status,
        String notes,
        String submittedBy,
        Instant submittedAt,
        String approvedBy,
        Instant approvedAt,
        String rejectionReason,
        String dispatchedBy,
        Instant dispatchedAt,
        String receivedBy,
        Instant receivedAt,
        String createdBy,
        Instant createdAt,
        Long version,
        List<StockTransferItemResponse> items
) {
    public record StockTransferItemResponse(
            Long id,
            Long productId,
            String productSku,
            String productName,
            Long sourceLocationId,
            Long destLocationId,
            String lotNumber,
            BigDecimal requestedQuantity,
            BigDecimal shippedQuantity,
            BigDecimal receivedQuantity,
            BigDecimal damagedQuantity,
            BigDecimal remainingToReceive
    ) {}
}
