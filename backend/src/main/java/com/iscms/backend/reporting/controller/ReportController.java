package com.iscms.backend.reporting.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.reporting.dto.ReportRows;
import com.iscms.backend.reporting.dto.SupplierPerformanceItem;
import com.iscms.backend.reporting.service.ReportingService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Reporting", description = "Operational reports (inventory, movements, purchases, sales, supplier performance) and CSV export")
public class ReportController {

    private final ReportingService reportingService;

    @GetMapping("/inventory")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Inventory balance & valuation report")
    public ResponseEntity<ApiResponse<List<ReportRows.InventoryReportRow>>> inventory(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long productId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportingService.getInventoryReport(warehouseId, categoryId, productId, actor)
        ));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Stock movement report")
    public ResponseEntity<ApiResponse<List<ReportRows.MovementReportRow>>> movements(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String movementType,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportingService.getMovementReport(warehouseId, productId, movementType, fromDate, toDate, actor)
        ));
    }

    @GetMapping("/purchases")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Purchase orders report")
    public ResponseEntity<ApiResponse<List<ReportRows.PurchaseReportRow>>> purchases(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportingService.getPurchaseReport(warehouseId, supplierId, status, fromDate, toDate, actor)
        ));
    }

    @GetMapping("/sales")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Sales orders report")
    public ResponseEntity<ApiResponse<List<ReportRows.SalesReportRow>>> sales(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportingService.getSalesReport(warehouseId, customerId, status, fromDate, toDate, actor)
        ));
    }

    @GetMapping("/supplier-performance")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Supplier order volume and fulfillment performance report")
    public ResponseEntity<ApiResponse<List<SupplierPerformanceItem>>> supplierPerformance(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reportingService.getSupplierPerformance(fromDate, toDate)));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('REPORT_EXPORT')")
    @Operation(summary = "Export report (INVENTORY, MOVEMENTS, PURCHASES, SALES) as UTF-8 CSV compatible with Excel")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(defaultValue = "INVENTORY") String type,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String normalizedType = switch (type == null ? "" : type.trim().toUpperCase()) {
            case "INVENTORY", "MOVEMENTS", "PURCHASES", "SALES" -> type.trim().toLowerCase();
            default -> "movements";
        };
        byte[] csv = reportingService.exportReportCsv(normalizedType, warehouseId, fromDate, toDate, actor);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"iscms-" + normalizedType + "-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
