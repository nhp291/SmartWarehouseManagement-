package com.iscms.backend.inventory.transfer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public record ReceiveStockTransferRequest(
        @NotEmpty(message = "Receive items must not be empty")
        List<@Valid ReceiveItemInput> items
) {
    public record ReceiveItemInput(
            @NotNull(message = "transferItemId is required")
            Long transferItemId,

            Long destLocationId,

            @NotNull(message = "receivedQuantity is required")
            @DecimalMin(value = "0.000")
            BigDecimal receivedQuantity,

            @DecimalMin(value = "0.000")
            BigDecimal damagedQuantity
    ) {}
}
