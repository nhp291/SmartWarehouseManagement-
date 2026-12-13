package com.iscms.backend.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record StockBalanceResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        Long warehouseId,
        String warehouseCode,
        String warehouseName,
        Long locationId,
        String lotNumber,
        LocalDate expiryDate,
        BigDecimal quantityOnHand,
        BigDecimal quantityReserved,
        BigDecimal quantityAvailable,
        BigDecimal quantityInTransit,
        BigDecimal averageUnitCost,
        BigDecimal minStockLevel,
        boolean lowStock,
        boolean outOfStock,
        Instant lastMovementAt
) {}
