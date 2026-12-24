package com.iscms.backend.inventory.adjustment.dto;

import com.iscms.backend.inventory.adjustment.entity.StockAdjustmentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record StockAdjustmentResponse(
        Long id,
        String adjustmentNumber,
        Long warehouseId,
        String warehouseName,
        Long stocktakeId,
        StockAdjustmentStatus status,
        String reason,
        String evidenceNote,
        String submittedBy,
        Instant submittedAt,
        String approvedBy,
        Instant approvedAt,
        String rejectionReason,
        String confirmedBy,
        Instant confirmedAt,
        String createdBy,
        Instant createdAt,
        Long version,
        List<StockAdjustmentItemResponse> items
) {
    public record StockAdjustmentItemResponse(
            Long id,
            Long productId,
            String productSku,
            String productName,
            Long locationId,
            String lotNumber,
            BigDecimal quantityDelta,
            BigDecimal unitCost,
            String reason
    ) {}
}
