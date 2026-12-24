package com.iscms.backend.inventory.stocktake.dto;

import com.iscms.backend.inventory.stocktake.entity.StocktakeStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record StocktakeResponse(
        Long id,
        String stocktakeNumber,
        Long warehouseId,
        String warehouseName,
        StocktakeStatus status,
        String notes,
        Instant startedAt,
        Instant completedAt,
        String completedBy,
        String createdBy,
        Instant createdAt,
        Long version,
        List<StocktakeItemResponse> items
) {
    public record StocktakeItemResponse(
            Long id,
            Long productId,
            String productSku,
            String productName,
            Long locationId,
            BigDecimal systemQuantity,
            BigDecimal countedQuantity,
            BigDecimal varianceQuantity,
            String varianceReason,
            String countedBy
    ) {}
}
