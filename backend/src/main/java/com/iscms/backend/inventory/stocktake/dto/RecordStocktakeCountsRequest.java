package com.iscms.backend.inventory.stocktake.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record RecordStocktakeCountsRequest(
        @NotEmpty(message = "At least one count entry is required")
        List<@Valid CountEntry> counts
) {
    public record CountEntry(
            @NotNull(message = "stocktakeItemId is required")
            Long stocktakeItemId,

            @NotNull(message = "countedQuantity is required")
            @DecimalMin(value = "0.000", message = "countedQuantity must be >= 0")
            BigDecimal countedQuantity,

            @Size(max = 500)
            String varianceReason
    ) {}
}
