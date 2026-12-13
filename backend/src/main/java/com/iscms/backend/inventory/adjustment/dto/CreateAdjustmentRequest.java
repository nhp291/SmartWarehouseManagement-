package com.iscms.backend.inventory.adjustment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateAdjustmentRequest(
        @NotNull(message = "warehouseId is required")
        Long warehouseId,

        Long stocktakeId,

        @NotBlank(message = "reason is required")
        @Size(max = 500)
        String reason,

        @Size(max = 1000)
        String evidenceNote,

        @NotEmpty(message = "Adjustment must contain at least one item")
        List<@Valid AdjustmentItemInput> items
) {
    public record AdjustmentItemInput(
            @NotNull(message = "productId is required")
            Long productId,
            Long locationId,
            @Size(max = 64)
            String lotNumber,
            @NotNull(message = "quantityDelta is required")
            BigDecimal quantityDelta,
            @DecimalMin(value = "0.00", message = "unitCost must be >= 0")
            BigDecimal unitCost,
            @Size(max = 500)
            String reason
    ) {}
}
