package com.iscms.backend.reporting.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.reporting.dto.DashboardSummaryResponse;
import com.iscms.backend.reporting.dto.InboundOutboundChartPoint;
import com.iscms.backend.reporting.dto.ProductPerformanceItem;
import com.iscms.backend.reporting.service.ReportingService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Real-time operational KPIs, inbound/outbound charts, and product analytics")
public class DashboardController {

    private final ReportingService reportingService;

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Get real-time dashboard KPIs and recent activities")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> summary(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reportingService.getDashboardSummary(warehouseId, fromDate, toDate, actor)));
    }

    @GetMapping("/inbound-outbound-chart")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Get daily inbound vs outbound movement chart series")
    public ResponseEntity<ApiResponse<List<InboundOutboundChartPoint>>> chart(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(reportingService.getInboundOutboundChart(warehouseId, fromDate, toDate, actor)));
    }

    @GetMapping("/top-selling")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Get top selling products based on confirmed outbound issues")
    public ResponseEntity<ApiResponse<List<ProductPerformanceItem>>> topSelling(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportingService.getTopSellingProducts(warehouseId, fromDate, toDate, limit, actor)
        ));
    }

    @GetMapping("/slow-moving")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    @Operation(summary = "Get slow-moving products in stock with no recent outbound movement")
    public ResponseEntity<ApiResponse<List<ProductPerformanceItem>>> slowMoving(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(defaultValue = "30") int daysWithoutOutbound,
            @RequestParam(defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportingService.getSlowMovingProducts(warehouseId, daysWithoutOutbound, limit, actor)
        ));
    }
}
