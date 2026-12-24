package com.iscms.backend.masterdata.product.dto;

import com.iscms.backend.masterdata.common.RecordStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        @Schema(example = "1")
        Long id,
        @Schema(example = "SKU-LAPTOP-001")
        String sku,
        @Schema(example = "ThinkPad X1 Carbon")
        String name,
        String description,
        String imageUrl,
        Long categoryId,
        String categoryName,
        Long unitId,
        String unitCode,
        BigDecimal purchasePrice,
        BigDecimal sellingPrice,
        BigDecimal minStockLevel,
        boolean trackExpiry,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {}
