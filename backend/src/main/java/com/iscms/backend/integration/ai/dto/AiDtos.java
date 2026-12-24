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
            Integer lookbackDays,
            Integer reviewPeriodDays
    ) {
        public ReorderScanRequest(Long warehouseId, Integer lookbackDays) {
            this(warehouseId, lookbackDays, 14);
        }
    }

    public record AnomalyScanRequest(
            Long warehouseId,
            Integer lookbackDays,
            Integer slowMovingDays,
            Integer overstockDays
    ) {
        public AnomalyScanRequest(Long warehouseId, Integer lookbackDays, Integer slowMovingDays) {
            this(warehouseId, lookbackDays, slowMovingDays, 60);
        }
    }

    public record AssistantQueryRequest(
            @NotBlank @Size(max = 1200) String question,
            Long warehouseId,
            Long conversationId
    ) {
        public AssistantQueryRequest(String question, Long warehouseId) {
            this(question, warehouseId, null);
        }
    }

    public record UpdateAlertStatusRequest(
            @NotBlank String status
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

    public record AiConversationItem(
            Long id,
            String title,
            Long warehouseId,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record AssistantTableBlock(
            String title,
            List<String> columns,
            List<List<String>> rows
    ) {}

    public record AiMessageItem(
            Long id,
            Long conversationId,
            String role,
            String content,
            String intent,
            List<String> usedScopes,
            List<String> deniedScopes,
            List<String> suggestions,
            List<AssistantTableBlock> dataTables,
            Boolean llmUsed,
            String llmProvider,
            Instant createdAt
    ) {}

    public record AiInventoryAlertItem(
            Long id,
            Long productId,
            String sku,
            String productName,
            Long warehouseId,
            String warehouseName,
            String alertType,
            String severity,
            BigDecimal actualValue,
            BigDecimal expectedValue,
            String description,
            String recommendation,
            String status,
            String handledBy,
            Instant handledAt,
            Instant detectedAt
    ) {}

    public record AiOverviewResponse(
            long openAlertsTotal,
            long criticalAlertsCount,
            long stockRiskCount,
            long overstockOrSlowCount,
            long latestReorderCount,
            long totalForecastRuns,
            Instant lastAnalysisAt,
            Map<String, Long> alertBreakdownByType,
            List<AiInventoryAlertItem> recentAlerts
    ) {}

    // --- FastAPI Wire DTOs (snake_case matching ai-service/app/schemas/*.py) ---

    public record DailyDemandPoint(
            String date,
            @JsonProperty("outbound_quantity") double outboundQuantity
    ) {}

    public record FastApiForecastRequest(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") Long warehouseId,
            @JsonProperty("horizon_days") int horizonDays,
            List<DailyDemandPoint> history
    ) {}

    public record ForecastDayItem(
            @JsonProperty("day_index") int dayIndex,
            @JsonProperty("forecast_date") String forecastDate,
            @JsonProperty("predicted_quantity") double predictedQuantity,
            @JsonProperty("lower_bound") Double lowerBound,
            @JsonProperty("upper_bound") Double upperBound
    ) {}

    public record ForecastEvaluationMetrics(
            @JsonProperty("holdout_days") int holdoutDays,
            Double mae,
            Double rmse,
            Double wape,
            Double mape,
            @JsonProperty("baseline_model") String baselineModel,
            @JsonProperty("baseline_mae") Double baselineMae,
            @JsonProperty("baseline_rmse") Double baselineRmse,
            @JsonProperty("candidates_evaluated") List<String> candidatesEvaluated
    ) {}

    public record ForecastResult(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") Long warehouseId,
            @JsonProperty("horizon_days") int horizonDays,
            @JsonProperty("predicted_total_demand") double predictedTotalDemand,
            @JsonProperty("daily_average_demand") double dailyAverageDemand,
            @JsonProperty("confidence_score") double confidenceScore,
            String method,
            @JsonProperty("data_quality") String dataQuality,
            String warning,
            @JsonProperty("generated_at") String generatedAt,
            @JsonProperty("evaluation_metrics") ForecastEvaluationMetrics evaluationMetrics,
            @JsonProperty("history_series") List<DailyDemandPoint> historySeries,
            @JsonProperty("daily_forecast") List<ForecastDayItem> dailyForecast
    ) {}

    public record ReorderCandidateInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("unit_code") String unitCode,
            @JsonProperty("current_stock") Double currentStock,
            @JsonProperty("reserved_stock") double reservedStock,
            @JsonProperty("available_quantity") double availableQuantity,
            @JsonProperty("incoming_quantity") double incomingQuantity,
            @JsonProperty("min_stock_level") double minStockLevel,
            @JsonProperty("safety_stock") Double safetyStock,
            @JsonProperty("lead_time_days") Integer leadTimeDays,
            @JsonProperty("avg_daily_demand") double avgDailyDemand,
            @JsonProperty("forecast_demand") Double forecastDemand,
            @JsonProperty("preferred_supplier_id") Long preferredSupplierId,
            @JsonProperty("preferred_supplier_name") String preferredSupplierName
    ) {}

    public record FastApiReorderRequest(
            @JsonProperty("review_period_days") int reviewPeriodDays,
            List<ReorderCandidateInput> candidates
    ) {}

    public record ReorderRecommendationItem(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("unit_code") String unitCode,
            @JsonProperty("current_stock") double currentStock,
            @JsonProperty("reserved_stock") double reservedStock,
            @JsonProperty("available_quantity") double availableQuantity,
            @JsonProperty("incoming_quantity") double incomingQuantity,
            @JsonProperty("min_stock_level") double minStockLevel,
            @JsonProperty("safety_stock") double safetyStock,
            @JsonProperty("forecast_demand") double forecastDemand,
            @JsonProperty("reorder_point") double reorderPoint,
            @JsonProperty("days_of_supply") Double daysOfSupply,
            @JsonProperty("recommended_order_quantity") double recommendedOrderQuantity,
            String urgency,
            @JsonProperty("suggested_supplier_id") Long suggestedSupplierId,
            @JsonProperty("suggested_supplier_name") String suggestedSupplierName,
            @JsonProperty("lead_time_days") int leadTimeDays,
            String rationale,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record ReorderResult(
            List<ReorderRecommendationItem> recommendations,
            @JsonProperty("skipped_covered_by_incoming") Integer skippedCoveredByIncoming,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record MovementInput(
            @JsonProperty("movement_id") long movementId,
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("movement_type") String movementType,
            double quantity,
            @JsonProperty("movement_at") String movementAt
    ) {}

    public record SlowMovingInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("on_hand") double onHand,
            @JsonProperty("min_stock_level") double minStockLevel,
            @JsonProperty("avg_daily_demand") double avgDailyDemand,
            @JsonProperty("days_since_last_outbound") int daysSinceLastOutbound
    ) {}

    public record StockStatusInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("on_hand") double onHand,
            double reserved,
            double available,
            @JsonProperty("min_stock_level") double minStockLevel,
            @JsonProperty("avg_daily_demand") double avgDailyDemand
    ) {}

    public record ProductDailyDemandInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("daily_quantities") List<Double> dailyQuantities
    ) {}

    public record FastApiAnomalyRequest(
            List<MovementInput> movements,
            @JsonProperty("slow_moving_candidates") List<SlowMovingInput> slowMovingCandidates,
            @JsonProperty("stock_items") List<StockStatusInput> stockItems,
            @JsonProperty("demand_series") List<ProductDailyDemandInput> demandSeries,
            @JsonProperty("slow_moving_days") int slowMovingDays,
            @JsonProperty("overstock_days") int overstockDays
    ) {}

    public record AnomalyFinding(
            @JsonProperty("anomaly_type") String anomalyType,
            String severity,
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("metric_value") double metricValue,
            @JsonProperty("expected_value") Double expectedValue,
            String description,
            String recommendation,
            @JsonProperty("detected_at") String detectedAt
    ) {}

    public record AnomalyResult(
            List<AnomalyFinding> anomalies,
            @JsonProperty("detected_at") String detectedAt
    ) {}

    public record ChatHistoryTurn(
            String role,
            String content
    ) {}

    public record FastApiAssistantRequest(
            String question,
            @JsonProperty("allowed_scopes") List<String> allowedScopes,
            @JsonProperty("denied_scopes") List<String> deniedScopes,
            @JsonProperty("inventory_summary") Map<String, Object> inventorySummary,
            @JsonProperty("purchase_summary") Map<String, Object> purchaseSummary,
            @JsonProperty("sales_summary") Map<String, Object> salesSummary,
            @JsonProperty("report_summary") Map<String, Object> reportSummary,
            @JsonProperty("forecast_summary") Map<String, Object> forecastSummary,
            @JsonProperty("reorder_summary") Map<String, Object> reorderSummary,
            @JsonProperty("anomaly_summary") Map<String, Object> anomalySummary,
            @JsonProperty("conversation_history") List<ChatHistoryTurn> conversationHistory,
            @JsonProperty("warehouse_scope_label") String warehouseScopeLabel
    ) {}

    public record AssistantResult(
            String answer,
            String intent,
            @JsonProperty("used_scopes") List<String> usedScopes,
            @JsonProperty("denied_scopes") List<String> deniedScopes,
            List<String> suggestions,
            @JsonProperty("data_tables") List<AssistantTableBlock> dataTables,
            @JsonProperty("llm_used") Boolean llmUsed,
            @JsonProperty("llm_provider") String llmProvider,
            @JsonProperty("generated_at") String generatedAt,
            @JsonProperty("conversation_id") Long conversationId,
            @JsonProperty("conversation_title") String conversationTitle
    ) {
        public AssistantResult withConversation(Long id, String title) {
            return new AssistantResult(
                    answer, intent, usedScopes, deniedScopes, suggestions, dataTables, llmUsed, llmProvider, generatedAt, id, title
            );
        }
    }
}
