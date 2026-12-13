package com.iscms.backend.inventory.dto;

import com.iscms.backend.inventory.entity.MovementType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record StockMovementResponse(
        Long id,
        String movementCode,
        Long productId,
        String productSku,
        String productName,
        Long warehouseId,
        String warehouseCode,
        Long locationId,
        MovementType movementType,
        String referenceType,
        Long referenceId,
        String referenceCode,
        String lotNumber,
        LocalDate expiryDate,
        BigDecimal quantityDelta,
        BigDecimal unitCost,
        BigDecimal balanceBefore,
        BigDecimal balanceAfter,
        String reason,
        String performedBy,
        Instant movementAt
) {}
