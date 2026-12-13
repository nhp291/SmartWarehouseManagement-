package com.iscms.backend.reporting.dto;

import java.math.BigDecimal;

public record SupplierPerformanceItem(
        Long supplierId,
        String supplierCode,
        String supplierName,
        long totalOrders,
        long receivedOrders,
        BigDecimal totalSpend
) {}
