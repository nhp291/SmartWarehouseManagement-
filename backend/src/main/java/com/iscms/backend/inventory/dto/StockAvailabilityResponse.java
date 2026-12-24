package com.iscms.backend.inventory.dto;

import java.math.BigDecimal;

public record StockAvailabilityResponse(
        Long productId,
        Long warehouseId,
        BigDecimal onHand,
        BigDecimal reserved,
        BigDecimal available,
        BigDecimal inTransit
) {}
