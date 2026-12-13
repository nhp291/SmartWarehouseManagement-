package com.iscms.backend.inventory.event;

import java.math.BigDecimal;

public record LowStockAlertEvent(
        Long productId,
        String productSku,
        String productName,
        Long warehouseId,
        BigDecimal currentQuantity,
        BigDecimal minStockLevel
) {}
