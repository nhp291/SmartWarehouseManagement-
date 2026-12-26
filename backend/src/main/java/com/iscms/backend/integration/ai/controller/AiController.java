package com.iscms.backend.integration.ai.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.integration.ai.dto.AiDtos;
import com.iscms.backend.integration.ai.service.AiAnalyticsService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Tag(name = "AI Integration", description = "AI Overview, Chatbot Conversations, Demand Forecasting, Smart Reorder, and Inventory Alerts")
@SecurityRequirement(name = "bearerAuth")
public class AiController {

    private final AiAnalyticsService aiAnalyticsService;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyAuthority('AI_FORECAST_READ', 'AI_REORDER_READ', 'AI_ANOMALY_READ', 'AI_ASSISTANT_ASK')")
    @Operation(summary = "AI executive overview", description = "Returns aggregated AI alerts, latest reorder recommendations count, and recent findings within user warehouse scopes.")
    public ResponseEntity<ApiResponse<AiDtos.AiOverviewResponse>> overview(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.getOverview(actor)));
    }

    @PostMapping({"/forecast", "/forecast/generate"})
    @PreAuthorize("hasAuthority('AI_FORECAST_READ')")
    @Operation(summary = "Generate product demand forecast", description = "Predicts 7, 14, or 30-day demand with temporal holdout evaluation via Python AI Service.")
    public ResponseEntity<ApiResponse<AiDtos.ForecastResult>> forecastDemand(
            @Valid @RequestBody AiDtos.DemandForecastRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Demand forecast generated", aiAnalyticsService.forecastDemand(request, actor)));
    }

    @PostMapping({"/reorder-recommendations", "/reorder-recommendations/generate"})
    @PreAuthorize("hasAuthority('AI_REORDER_READ')")
    @Operation(summary = "Generate smart reorder recommendations", description = "Computes net inventory position minus incoming approved POs vs ROP via AI Service. Advisory only.")
    public ResponseEntity<ApiResponse<AiDtos.ReorderResult>> reorderRecommendations(
            @RequestBody(required = false) AiDtos.ReorderScanRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Reorder recommendations generated", aiAnalyticsService.getReorderRecommendations(request, actor)));
    }

    @PostMapping({"/anomalies", "/inventory-alerts/detect"})
    @PreAuthorize("hasAuthority('AI_ANOMALY_READ')")
    @Operation(summary = "Detect inventory anomalies & persist alerts", description = "Detects out-of-stock, low stock, overstock, slow moving, demand Z-score spikes, and movement outliers.")
    public ResponseEntity<ApiResponse<AiDtos.AnomalyResult>> detectAnomalies(
            @RequestBody(required = false) AiDtos.AnomalyScanRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Anomaly detection completed", aiAnalyticsService.detectAnomalies(request, actor)));
    }

    @GetMapping("/inventory-alerts")
    @PreAuthorize("hasAuthority('AI_ANOMALY_READ')")
    @Operation(summary = "List persisted AI inventory alerts", description = "Filterable by status, severity, alertType, and warehouseId within caller warehouse scope.")
    public ResponseEntity<ApiResponse<PageResponse<AiDtos.AiInventoryAlertItem>>> listInventoryAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String alertType,
            @RequestParam(required = false) Long warehouseId,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.listAlerts(status, severity, alertType, warehouseId, actor, pageable)));
    }

    @PatchMapping("/inventory-alerts/{id}/status")
    @PreAuthorize("hasAuthority('AI_ALERT_MANAGE')")
    @Operation(summary = "Update AI inventory alert status", description = "Updates status to OPEN, ACKNOWLEDGED, RESOLVED, or DISMISSED. Requires AI_ALERT_MANAGE.")
    public ResponseEntity<ApiResponse<AiDtos.AiInventoryAlertItem>> updateAlertStatus(
            @PathVariable Long id,
            @Valid @RequestBody AiDtos.UpdateAlertStatusRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Alert status updated", aiAnalyticsService.updateAlertStatus(id, request, actor)));
    }

    @PostMapping({"/assistant", "/chat"})
    @PreAuthorize("hasAuthority('AI_ASSISTANT_ASK')")
    @Operation(summary = "Chat with RBAC-scoped AI assistant", description = "Persists conversation turn and answers strictly within caller RBAC permissions and warehouse scope.")
    public ResponseEntity<ApiResponse<AiDtos.AssistantResult>> askAssistant(
            @Valid @RequestBody AiDtos.AssistantQueryRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Assistant response generated", aiAnalyticsService.askAssistant(request, actor)));
    }

    @GetMapping("/conversations")
    @PreAuthorize("hasAuthority('AI_ASSISTANT_ASK')")
    @Operation(summary = "List user AI chat conversations")
    public ResponseEntity<ApiResponse<PageResponse<AiDtos.AiConversationItem>>> listConversations(
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.listConversations(actor, pageable)));
    }

    @GetMapping("/conversations/{id}/messages")
    @PreAuthorize("hasAuthority('AI_ASSISTANT_ASK')")
    @Operation(summary = "Get messages for an owned AI conversation")
    public ResponseEntity<ApiResponse<List<AiDtos.AiMessageItem>>> getConversationMessages(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.getConversationMessages(id, actor)));
    }

    @DeleteMapping("/conversations/{id}")
    @PreAuthorize("hasAuthority('AI_ASSISTANT_ASK')")
    @Operation(summary = "Delete an owned AI conversation")
    public ResponseEntity<ApiResponse<Void>> deleteConversation(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        aiAnalyticsService.deleteConversation(id, actor);
        return ResponseEntity.ok(ApiResponse.ok("Conversation deleted", null));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyAuthority('AI_FORECAST_READ', 'AI_REORDER_READ', 'AI_ANOMALY_READ')")
    @Operation(summary = "List saved AI analysis runs", description = "Returns paginated persisted AI forecast, reorder, and anomaly scan records.")
    public ResponseEntity<ApiResponse<PageResponse<AiDtos.AiRecommendationHistoryItem>>> listHistory(
            @RequestParam(required = false) String type,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.listHistory(type, actor, pageable)));
    }

    @GetMapping("/expiry-risk")
    @PreAuthorize("hasAnyAuthority('AI_ANOMALY_READ', 'AI_FORECAST_READ')")
    @Operation(summary = "AI Expiry Risk & FEFO Optimization", description = "Predicts expiring lot quantities at risk of spoilage based on outbound velocity.")
    public ResponseEntity<ApiResponse<AiDtos.ExpiryRiskResult>> expiryRisk(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false, defaultValue = "60") Integer horizonDays,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.analyzeExpiryRisk(warehouseId, horizonDays, actor)));
    }

    @GetMapping("/rebalancing")
    @PreAuthorize("hasAnyAuthority('AI_REORDER_READ', 'AI_ANOMALY_READ')")
    @Operation(summary = "Inter-Warehouse Stock Rebalancing", description = "Matches overstocked warehouses with low-stock warehouses for internal transfers.")
    public ResponseEntity<ApiResponse<AiDtos.RebalancingResult>> rebalancing(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.suggestRebalancing(actor)));
    }

    @GetMapping("/supplier-scorecard")
    @PreAuthorize("hasAnyAuthority('AI_REORDER_READ', 'PURCHASE_READ')")
    @Operation(summary = "Supplier Scorecard & Lead-Time AI", description = "Scores active suppliers on OTIF, fill rate, and lead-time consistency.")
    public ResponseEntity<ApiResponse<AiDtos.SupplierScorecardResult>> supplierScorecard(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.evaluateSuppliers(actor)));
    }

    @GetMapping("/abc-xyz")
    @PreAuthorize("hasAnyAuthority('AI_FORECAST_READ', 'AI_REORDER_READ', 'AI_ANOMALY_READ')")
    @Operation(summary = "ABC-XYZ Inventory Segmentation", description = "Classifies SKUs by Pareto value and demand CV with cycle-count frequency.")
    public ResponseEntity<ApiResponse<AiDtos.AbcXyzResult>> abcXyz(
            @RequestParam(required = false) Long warehouseId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.computeAbcXyz(warehouseId, actor)));
    }

    @PostMapping("/what-if")
    @PreAuthorize("hasAnyAuthority('AI_FORECAST_READ', 'AI_REORDER_READ')")
    @Operation(summary = "Supply Chain What-If Simulator", description = "Simulates demand surges and lead-time delays to estimate stockout risk and budget impact.")
    public ResponseEntity<ApiResponse<AiDtos.WhatIfResult>> whatIf(
            @RequestBody(required = false) AiDtos.WhatIfSimulationRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.simulateWhatIf(request, actor)));
    }

    @GetMapping("/shrinkage-audit")
    @PreAuthorize("hasAuthority('AI_ANOMALY_READ')")
    @Operation(summary = "Audit & Shrinkage Intelligence", description = "Detects recurring negative adjustments and shrinkage patterns across warehouses and SKUs.")
    public ResponseEntity<ApiResponse<AiDtos.ShrinkageAuditResult>> shrinkageAudit(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false, defaultValue = "90") Integer lookbackDays,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.analyzeShrinkage(warehouseId, lookbackDays, actor)));
    }

    @GetMapping("/briefing")
    @PreAuthorize("hasAnyAuthority('AI_FORECAST_READ', 'AI_REORDER_READ', 'AI_ANOMALY_READ', 'AI_ASSISTANT_ASK')")
    @Operation(summary = "Role-Based Executive Briefing", description = "Generates a concise daily operational briefing tailored to caller role and warehouse scope.")
    public ResponseEntity<ApiResponse<AiDtos.ExecutiveBriefingResult>> briefing(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.generateBriefing(actor)));
    }

    @PostMapping("/ocr-receipt")
    @PreAuthorize("hasAnyAuthority('RECEIPT_CREATE', 'AI_ASSISTANT_ASK')")
    @Operation(summary = "AI OCR Receipt Verification", description = "Extracts SKU, quantity, lot, and expiry from delivery documents and reconciles against PO.")
    public ResponseEntity<ApiResponse<AiDtos.ReceiptOcrResult>> ocrReceipt(
            @RequestBody AiDtos.ReceiptOcrVerifyRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.parseReceiptDocument(request, actor)));
    }
}
