package com.iscms.backend.purchase.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PurchaseOrderItemRequest(
        @NotNull(message = "productId is required")
        Long productId,

        @NotNull(message = "orderedQuantity is required")
        @DecimalMin(value = "0.001", message = "orderedQuantity must be > 0")
        BigDecimal orderedQuantity,

        @NotNull(message = "unitPrice is required")
        @DecimalMin(value = "0.00", message = "unitPrice must be >= 0")
        BigDecimal unitPrice
) {}
