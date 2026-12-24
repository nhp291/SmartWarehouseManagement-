package com.iscms.backend.inventory.dto;

import java.math.BigDecimal;

public record StockSummaryResponse(
        Long productId,
        String productSku,
        String productName,
        BigDecimal totalOnHand,
        BigDecimal totalReserved,
        BigDecimal totalAvailable,
        BigDecimal totalInTransit,
        BigDecimal minStockLevel,
        BigDecimal totalValue,
        boolean lowStock,
        boolean outOfStock
) {}
