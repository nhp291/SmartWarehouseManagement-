package com.iscms.backend.purchase.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreatePurchaseOrderRequest(
        @NotNull(message = "supplierId is required")
        Long supplierId,

        @NotNull(message = "warehouseId is required")
        Long warehouseId,

        LocalDate orderDate,

        LocalDate expectedDate,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Purchase order must have at least one item")
        List<@Valid PurchaseOrderItemRequest> items
) {}
