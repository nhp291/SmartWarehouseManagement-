package com.iscms.backend.reporting.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DashboardSummaryResponse(
        long totalProducts,
        long totalWarehouses,
        BigDecimal totalInventoryValue,
        long totalPurchaseOrders,
        long totalSalesOrders,
        long lowStockProducts,
        long outOfStockProducts,
        BigDecimal totalInboundQuantity,
        BigDecimal totalOutboundQuantity,
        List<RecentActivityItem> recentActivities
) {
    public record RecentActivityItem(
            String source,
            String code,
            String description,
            String actor,
            Instant occurredAt
    ) {}
}
