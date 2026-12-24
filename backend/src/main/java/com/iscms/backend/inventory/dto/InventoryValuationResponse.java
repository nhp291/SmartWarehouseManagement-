package com.iscms.backend.inventory.dto;

import java.math.BigDecimal;
import java.util.List;

public record InventoryValuationResponse(
        BigDecimal totalValuation,
        long totalSkusInStock,
        List<WarehouseValuationItem> byWarehouse
) {
    public record WarehouseValuationItem(
            Long warehouseId,
            String warehouseCode,
            String warehouseName,
            BigDecimal totalQuantity,
            BigDecimal totalValue
    ) {}
}
