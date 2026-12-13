package com.iscms.backend.purchase.receipt.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateGoodsReceiptRequest(
        @NotNull(message = "purchaseOrderId is required")
        Long purchaseOrderId,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Goods receipt must contain at least one item")
        List<@Valid GoodsReceiptItemRequest> items
) {
    public record GoodsReceiptItemRequest(
            @NotNull(message = "poItemId is required")
            Long poItemId,

            Long locationId,

            @Size(max = 64)
            String lotNumber,

            LocalDate expiryDate,

            @NotNull(message = "receivedQuantity is required")
            @DecimalMin(value = "0.000", message = "receivedQuantity must be >= 0")
            BigDecimal receivedQuantity,

            @DecimalMin(value = "0.000")
            BigDecimal shortageQuantity,

            @DecimalMin(value = "0.000")
            BigDecimal damagedQuantity,

            @Size(max = 500)
            String conditionNotes
    ) {}
}
