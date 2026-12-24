package com.iscms.backend.inventory.transfer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateStockTransferRequest(
        @NotNull(message = "sourceWarehouseId is required")
        Long sourceWarehouseId,

        @NotNull(message = "destWarehouseId is required")
        Long destWarehouseId,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Stock transfer must contain at least one item")
        List<@Valid TransferItemInput> items
) {
    public record TransferItemInput(
            @NotNull(message = "productId is required")
            Long productId,
            Long sourceLocationId,
            Long destLocationId,
            @Size(max = 64)
            String lotNumber,
            @NotNull(message = "requestedQuantity is required")
            @DecimalMin(value = "0.001", message = "requestedQuantity must be > 0")
            BigDecimal requestedQuantity
    ) {}
}
