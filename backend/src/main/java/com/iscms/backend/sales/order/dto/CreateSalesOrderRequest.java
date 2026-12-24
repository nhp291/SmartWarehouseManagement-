package com.iscms.backend.sales.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateSalesOrderRequest(
        @NotNull(message = "customerId is required")
        Long customerId,

        @NotNull(message = "warehouseId is required")
        Long warehouseId,

        LocalDate orderDate,

        LocalDate requestedDeliveryDate,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Sales order must have at least one item")
        List<@Valid SalesOrderItemRequest> items
) {
    public record SalesOrderItemRequest(
            @NotNull(message = "productId is required")
            Long productId,

            @NotNull(message = "orderedQuantity is required")
            @DecimalMin(value = "0.001", message = "orderedQuantity must be > 0")
            BigDecimal orderedQuantity,

            @DecimalMin(value = "0.00", message = "unitPrice must be >= 0")
            BigDecimal unitPrice
    ) {}
}
