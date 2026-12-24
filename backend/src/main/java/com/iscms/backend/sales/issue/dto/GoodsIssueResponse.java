package com.iscms.backend.sales.issue.dto;

import com.iscms.backend.sales.issue.entity.DeliveryStatus;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record GoodsIssueResponse(
        Long id,
        String issueNumber,
        Long salesOrderId,
        String soNumber,
        Long warehouseId,
        String warehouseName,
        GoodsIssueStatus status,
        DeliveryStatus deliveryStatus,
        String notes,
        String preparedBy,
        String submittedBy,
        Instant submittedAt,
        String confirmedBy,
        Instant confirmedAt,
        String createdBy,
        Instant createdAt,
        Long version,
        List<GoodsIssueItemResponse> items
) {
    public record GoodsIssueItemResponse(
            Long id,
            Long soItemId,
            Long productId,
            String productSku,
            String productName,
            Long locationId,
            String lotNumber,
            BigDecimal requestedQuantity,
            BigDecimal issuedQuantity,
            BigDecimal unitPrice
    ) {}
}
