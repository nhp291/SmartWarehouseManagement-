package com.iscms.backend.masterdata.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateProductRequest(
        @Schema(example = "SKU-LAPTOP-001")
        @NotBlank(message = "SKU is required")
        @Size(max = 64)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "SKU must be uppercase alphanumeric with underscores or hyphens")
        String sku,

        @Schema(example = "ThinkPad X1 Carbon")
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
        @DecimalMin(value = "0.00", message = "purchasePrice must be >= 0")
        BigDecimal purchasePrice,

        @NotNull(message = "sellingPrice is required")
        @DecimalMin(value = "0.00", message = "sellingPrice must be >= 0")
        BigDecimal sellingPrice,

        @NotNull(message = "minStockLevel is required")
        @DecimalMin(value = "0.000", message = "minStockLevel must be >= 0")
        BigDecimal minStockLevel,

        boolean trackExpiry
) {}
