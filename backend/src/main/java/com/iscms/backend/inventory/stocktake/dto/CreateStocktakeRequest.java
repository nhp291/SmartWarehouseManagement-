package com.iscms.backend.inventory.stocktake.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateStocktakeRequest(
        @NotNull(message = "warehouseId is required")
        Long warehouseId,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Stocktake must include at least one item")
        List<@Valid StocktakeItemInput> items
) {
    public record StocktakeItemInput(
            @NotNull(message = "productId is required")
            Long productId,
            Long locationId
    ) {}
}
