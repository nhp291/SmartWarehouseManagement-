package com.iscms.backend.sales.order.dto;

import com.iscms.backend.sales.order.entity.SalesOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SalesOrderResponse(
        Long id,
        String soNumber,
        Long customerId,
        String customerName,
        Long warehouseId,
        String warehouseName,
        LocalDate orderDate,
        LocalDate requestedDeliveryDate,
        SalesOrderStatus status,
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
        List<SalesOrderItemResponse> items
) {
    public record SalesOrderItemResponse(
            Long id,
            Long productId,
            String productSku,
            String productName,
            BigDecimal orderedQuantity,
            BigDecimal issuedQuantity,
            BigDecimal remainingQuantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {}
}
