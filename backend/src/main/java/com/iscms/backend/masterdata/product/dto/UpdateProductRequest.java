package com.iscms.backend.masterdata.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @Schema(example = "ThinkPad X1 Carbon Gen 12")
        @NotBlank(message = "Product name is required")
        @Size(max = 200)
        String name,

        String description,

        @Size(max = 500)
        String imageUrl,

        @NotNull(message = "categoryId is required")
        Long categoryId,

        @NotNull(message = "unitId is required")
        Long unitId,

        @NotNull(message = "purchasePrice is required")
        @DecimalMin(value = "0.00")
        BigDecimal purchasePrice,

        @NotNull(message = "sellingPrice is required")
        @DecimalMin(value = "0.00")
        BigDecimal sellingPrice,

        @NotNull(message = "minStockLevel is required")
        @DecimalMin(value = "0.000")
        BigDecimal minStockLevel,

        boolean trackExpiry
) {}
