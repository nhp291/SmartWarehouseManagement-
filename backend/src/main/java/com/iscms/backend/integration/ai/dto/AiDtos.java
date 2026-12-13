package com.iscms.backend.integration.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class AiDtos {

    private AiDtos() {}

    // --- Backend API Request DTOs ---

    public record DemandForecastRequest(
            @NotNull Long productId,
            Long warehouseId,
            Integer horizonDays
    ) {}

    public record ReorderScanRequest(
            Long warehouseId,
            Integer lookbackDays
    ) {}

    public record AnomalyScanRequest(
            Long warehouseId,
            Integer lookbackDays,
            Integer slowMovingDays
    ) {}

    public record AssistantQueryRequest(
            @NotBlank @Size(max = 1000) String question,
            Long warehouseId
    ) {}

    public record AiRecommendationHistoryItem(
            Long id,
            String recommendationType,
            Long productId,
            Long warehouseId,
            Integer horizonDays,
            BigDecimal predictedDemand,
            BigDecimal recommendedQty,
            BigDecimal confidenceScore,
            String payloadJson,
            String requestedBy,
            Instant createdAt
    ) {}

    // --- FastAPI Wire DTOs (snake_case matching ai-service/app/schemas/ai.py) ---

    public record DailyDemandPoint(
            String date,
            @JsonProperty("outbound_quantity") double outboundQuantity
    ) {}

    public record FastApiForecastRequest(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("warehouse_id") Long warehouseId,
            @JsonProperty("horizon_days") int horizonDays,
            List<DailyDemandPoint> history
    ) {}

    public record ForecastDayItem(
            @JsonProperty("day_index") int dayIndex,
            @JsonProperty("predicted_quantity") double predictedQuantity
    ) {}

    public record ForecastResult(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("warehouse_id") Long warehouseId,
            @JsonProperty("horizon_days") int horizonDays,
            @JsonProperty("predicted_total_demand") double predictedTotalDemand,
            @JsonProperty("daily_average_demand") double dailyAverageDemand,
            @JsonProperty("confidence_score") double confidenceScore,
            String method,
            @JsonProperty("daily_forecast") List<ForecastDayItem> dailyForecast
    ) {}

    public record ReorderCandidateInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("available_quantity") double availableQuantity,
            @JsonProperty("min_stock_level") double minStockLevel,
            @JsonProperty("lead_time_days") int leadTimeDays,
            @JsonProperty("avg_daily_demand") double avgDailyDemand,
            @JsonProperty("preferred_supplier_id") Long preferredSupplierId,
            @JsonProperty("preferred_supplier_name") String preferredSupplierName
    ) {}

    public record FastApiReorderRequest(
            List<ReorderCandidateInput> candidates
    ) {}

    public record ReorderRecommendationItem(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("available_quantity") double availableQuantity,
            @JsonProperty("reorder_point") double reorderPoint,
            @JsonProperty("days_of_supply") Double daysOfSupply,
            @JsonProperty("recommended_order_quantity") double recommendedOrderQuantity,
            String urgency,
            @JsonProperty("suggested_supplier_id") Long suggestedSupplierId,
            @JsonProperty("suggested_supplier_name") String suggestedSupplierName,
            String rationale
    ) {}

    public record ReorderResult(
            List<ReorderRecommendationItem> recommendations
    ) {}

    public record MovementInput(
            @JsonProperty("movement_id") long movementId,
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("movement_type") String movementType,
            double quantity,
            @JsonProperty("movement_at") String movementAt
    ) {}

    public record SlowMovingInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("on_hand") double onHand,
            @JsonProperty("days_since_last_outbound") int daysSinceLastOutbound
    ) {}

    public record FastApiAnomalyRequest(
            List<MovementInput> movements,
            @JsonProperty("slow_moving_candidates") List<SlowMovingInput> slowMovingCandidates
    ) {}

    public record AnomalyFinding(
            @JsonProperty("anomaly_type") String anomalyType,
            String severity,
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("metric_value") double metricValue,
            String description
    ) {}

    public record AnomalyResult(
            List<AnomalyFinding> anomalies
    ) {}

    public record FastApiAssistantRequest(
            String question,
            @JsonProperty("allowed_scopes") List<String> allowedScopes,
            @JsonProperty("denied_scopes") List<String> deniedScopes,
            @JsonProperty("inventory_summary") Map<String, Object> inventorySummary,
            @JsonProperty("purchase_summary") Map<String, Object> purchaseSummary,
            @JsonProperty("sales_summary") Map<String, Object> salesSummary,
            @JsonProperty("report_summary") Map<String, Object> reportSummary
    ) {}

    public record AssistantResult(
            String answer,
            @JsonProperty("used_scopes") List<String> usedScopes,
            @JsonProperty("denied_scopes") List<String> deniedScopes,
            List<String> suggestions
    ) {}
}
