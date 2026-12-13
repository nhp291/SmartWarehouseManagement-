package com.iscms.backend.purchase.order.dto;

import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PurchaseOrderResponse(
        Long id,
        String poNumber,
        Long supplierId,
        String supplierName,
        Long warehouseId,
        String warehouseName,
        LocalDate orderDate,
        LocalDate expectedDate,
        PurchaseOrderStatus status,
        BigDecimal totalAmount,
        String notes,
        String submittedBy,
        Instant submittedAt,
        String approvedBy,
        Instant approvedAt,
        String rejectionReason,
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        Long version,
        List<PurchaseOrderItemResponse> items
) {
    public record PurchaseOrderItemResponse(
            Long id,
            Long productId,
            String productSku,
            String productName,
            BigDecimal orderedQuantity,
            BigDecimal receivedQuantity,
            BigDecimal remainingQuantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {}
}
