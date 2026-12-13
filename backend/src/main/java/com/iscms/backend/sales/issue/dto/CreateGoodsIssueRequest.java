package com.iscms.backend.sales.issue.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateGoodsIssueRequest(
        @NotNull(message = "salesOrderId is required")
        Long salesOrderId,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Goods issue must contain at least one item")
        List<@Valid GoodsIssueItemRequest> items
) {
    public record GoodsIssueItemRequest(
            @NotNull(message = "soItemId is required")
            Long soItemId,

            Long locationId,

            @Size(max = 64)
            String lotNumber,

            @NotNull(message = "issuedQuantity is required")
            @DecimalMin(value = "0.001", message = "issuedQuantity must be > 0")
            BigDecimal issuedQuantity
    ) {}
}
