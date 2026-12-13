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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Tag(name = "AI Integration", description = "Demand forecasting, smart reorder recommendations, anomaly detection, and RBAC-scoped AI assistant")
@SecurityRequirement(name = "bearerAuth")
public class AiController {

    private final AiAnalyticsService aiAnalyticsService;

    @PostMapping("/forecast")
    @PreAuthorize("hasAuthority('AI_FORECAST_READ')")
    @Operation(summary = "Forecast product demand", description = "Predicts 7, 14, or 30-day product demand via Python AI Service using outbound stock movements. Requires AI_FORECAST_READ.")
    public ResponseEntity<ApiResponse<AiDtos.ForecastResult>> forecastDemand(
            @Valid @RequestBody AiDtos.DemandForecastRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Demand forecast generated", aiAnalyticsService.forecastDemand(request, actor)));
    }

    @PostMapping("/reorder-recommendations")
    @PreAuthorize("hasAuthority('AI_REORDER_READ')")
    @Operation(summary = "Generate smart reorder recommendations", description = "Evaluates available stock, demand velocity, and supplier history via AI Service. Advisory only; does not auto-create or approve POs. Requires AI_REORDER_READ.")
    public ResponseEntity<ApiResponse<AiDtos.ReorderResult>> reorderRecommendations(
            @RequestBody(required = false) AiDtos.ReorderScanRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Reorder recommendations generated", aiAnalyticsService.getReorderRecommendations(request, actor)));
    }

    @PostMapping("/anomalies")
    @PreAuthorize("hasAuthority('AI_ANOMALY_READ')")
    @Operation(summary = "Detect inventory anomalies and slow-moving stock", description = "Runs IsolationForest anomaly detection and slow-moving analysis on stock movements. Requires AI_ANOMALY_READ.")
    public ResponseEntity<ApiResponse<AiDtos.AnomalyResult>> detectAnomalies(
            @RequestBody(required = false) AiDtos.AnomalyScanRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Anomaly detection completed", aiAnalyticsService.detectAnomalies(request, actor)));
    }

    @PostMapping("/assistant")
    @PreAuthorize("hasAuthority('AI_ASSISTANT_ASK')")
    @Operation(summary = "Ask RBAC-scoped AI assistant", description = "Answers supply chain questions strictly within the caller's INVENTORY_READ, PURCHASE_READ, SALES_READ, REPORT_READ, and warehouse scope permissions. Requires AI_ASSISTANT_ASK.")
    public ResponseEntity<ApiResponse<AiDtos.AssistantResult>> askAssistant(
            @Valid @RequestBody AiDtos.AssistantQueryRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Assistant response generated", aiAnalyticsService.askAssistant(request, actor)));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyAuthority('AI_FORECAST_READ', 'AI_REORDER_READ', 'AI_ANOMALY_READ')")
    @Operation(summary = "List saved AI recommendations history", description = "Returns paginated persisted AI forecast, reorder, and anomaly scan records.")
    public ResponseEntity<ApiResponse<PageResponse<AiDtos.AiRecommendationHistoryItem>>> listHistory(
            @RequestParam(required = false) String type,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(aiAnalyticsService.listHistory(type, actor, pageable)));
    }
}
