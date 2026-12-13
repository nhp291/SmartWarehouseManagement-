package com.iscms.backend.purchase.receipt.dto;

import com.iscms.backend.purchase.receipt.entity.GoodsReceiptStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record GoodsReceiptResponse(
        Long id,
        String receiptNumber,
        Long purchaseOrderId,
        String poNumber,
        Long warehouseId,
        String warehouseName,
        GoodsReceiptStatus status,
        String notes,
        String receivedBy,
        String submittedBy,
        Instant submittedAt,
        String confirmedBy,
        Instant confirmedAt,
        String createdBy,
        Instant createdAt,
        Long version,
        List<GoodsReceiptItemResponse> items
) {
    public record GoodsReceiptItemResponse(
            Long id,
            Long poItemId,
            Long productId,
            String productSku,
            String productName,
            Long locationId,
            String lotNumber,
            LocalDate expiryDate,
            BigDecimal expectedQuantity,
            BigDecimal receivedQuantity,
            BigDecimal shortageQuantity,
            BigDecimal damagedQuantity,
            BigDecimal unitCost,
            String conditionNotes
    ) {}
}
