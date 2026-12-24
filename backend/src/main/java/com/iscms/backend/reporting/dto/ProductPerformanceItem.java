package com.iscms.backend.reporting.dto;

import java.math.BigDecimal;

public record ProductPerformanceItem(
        Long productId,
        String sku,
        String productName,
        BigDecimal quantity,
        BigDecimal amount
) {}
