package com.iscms.backend.reporting.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class ReportRows {

    private ReportRows() {
    }

    public record InventoryReportRow(
            Long productId,
            String sku,
            String productName,
            String categoryName,
            Long warehouseId,
            String warehouseName,
            BigDecimal quantityOnHand,
            BigDecimal quantityReserved,
            BigDecimal quantityAvailable,
            BigDecimal quantityInTransit,
            BigDecimal averageUnitCost,
            BigDecimal totalValue,
            BigDecimal minStockLevel
    ) {}

    public record MovementReportRow(
            String movementCode,
            String movementType,
            String referenceCode,
            String sku,
            String productName,
            String warehouseName,
            BigDecimal quantityDelta,
            BigDecimal unitCost,
            String performedBy,
            Instant movementAt
    ) {}

    public record PurchaseReportRow(
            Long id,
            String poNumber,
            String supplierName,
            String warehouseName,
            LocalDate orderDate,
            String status,
            BigDecimal totalAmount
    ) {}

    public record SalesReportRow(
            Long id,
            String soNumber,
            String customerName,
            String warehouseName,
            LocalDate orderDate,
            String status,
            BigDecimal totalAmount
    ) {}
}
