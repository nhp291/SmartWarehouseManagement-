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

    public record AssistantAction(
            @JsonProperty("action_type") String actionType,
            String label,
            String route,
            Map<String, Object> payload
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
            List<AssistantAction> proposedActions,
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
            List<DailyDemandPoint> history,
            @JsonProperty("category_avg_daily_demand") Double categoryAvgDailyDemand
    ) {
        public FastApiForecastRequest(long productId, String sku, String productName, Long warehouseId, int horizonDays, List<DailyDemandPoint> history) {
            this(productId, sku, productName, warehouseId, horizonDays, history, null);
        }
    }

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
            @JsonProperty("lead_time_std_dev") Double leadTimeStdDev,
            @JsonProperty("avg_daily_demand") double avgDailyDemand,
            @JsonProperty("demand_std_dev") Double demandStdDev,
            @JsonProperty("service_level") double serviceLevel,
            @JsonProperty("unit_cost") Double unitCost,
            @JsonProperty("min_order_qty") Double minOrderQty,
            @JsonProperty("order_multiple") Double orderMultiple,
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
            @JsonProperty("safety_stock_method") String safetyStockMethod,
            @JsonProperty("eoq_quantity") Double eoqQuantity,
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
            @JsonProperty("proposed_actions") List<AssistantAction> proposedActions,
            @JsonProperty("llm_used") Boolean llmUsed,
            @JsonProperty("llm_provider") String llmProvider,
            @JsonProperty("generated_at") String generatedAt,
            @JsonProperty("conversation_id") Long conversationId,
            @JsonProperty("conversation_title") String conversationTitle
    ) {
        public AssistantResult withConversation(Long id, String title) {
            return new AssistantResult(
                    answer, intent, usedScopes, deniedScopes, suggestions, dataTables, proposedActions, llmUsed, llmProvider, generatedAt, id, title
            );
        }
    }

    // --- New Supply Chain Intelligence & OCR DTOs ---

    public record WhatIfSimulationRequest(
            Long warehouseId,
            Double demandMultiplier,
            Integer leadTimeDeltaDays,
            Integer horizonDays
    ) {}

    public record ReceiptOcrVerifyRequest(
            String imageBase64,
            String mimeType,
            String rawText,
            String poNumber
    ) {}

    public record ExpiringLotInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("lot_number") String lotNumber,
            @JsonProperty("expiry_date") String expiryDate,
            @JsonProperty("days_until_expiry") int daysUntilExpiry,
            @JsonProperty("quantity_on_hand") double quantityOnHand,
            @JsonProperty("avg_daily_demand") double avgDailyDemand,
            @JsonProperty("unit_cost") double unitCost
    ) {}

    public record FastApiExpiryRiskRequest(
            List<ExpiringLotInput> lots,
            @JsonProperty("horizon_days") int horizonDays
    ) {}

    public record ExpiryRiskItem(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("lot_number") String lotNumber,
            @JsonProperty("expiry_date") String expiryDate,
            @JsonProperty("days_until_expiry") int daysUntilExpiry,
            @JsonProperty("quantity_on_hand") double quantityOnHand,
            @JsonProperty("expected_consumption") double expectedConsumption,
            @JsonProperty("at_risk_quantity") double atRiskQuantity,
            @JsonProperty("estimated_loss_value") double estimatedLossValue,
            @JsonProperty("risk_level") String riskLevel,
            @JsonProperty("recommended_action") String recommendedAction,
            String rationale
    ) {}

    public record ExpiryRiskResult(
            List<ExpiryRiskItem> items,
            @JsonProperty("total_at_risk_quantity") double totalAtRiskQuantity,
            @JsonProperty("total_estimated_loss_value") double totalEstimatedLossValue,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record WarehouseStockNode(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("available_quantity") double availableQuantity,
            @JsonProperty("min_stock_level") double minStockLevel,
            @JsonProperty("avg_daily_demand") double avgDailyDemand
    ) {}

    public record FastApiRebalancingRequest(
            List<WarehouseStockNode> nodes,
            @JsonProperty("target_cover_days") int targetCoverDays,
            @JsonProperty("excess_cover_days") int excessCoverDays
    ) {}

    public record RebalancingSuggestion(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("source_warehouse_id") long sourceWarehouseId,
            @JsonProperty("source_warehouse_name") String sourceWarehouseName,
            @JsonProperty("target_warehouse_id") long targetWarehouseId,
            @JsonProperty("target_warehouse_name") String targetWarehouseName,
            @JsonProperty("source_available") double sourceAvailable,
            @JsonProperty("target_available") double targetAvailable,
            @JsonProperty("suggested_transfer_qty") double suggestedTransferQty,
            String priority,
            String rationale
    ) {}

    public record RebalancingResult(
            List<RebalancingSuggestion> suggestions,
            @JsonProperty("total_units_rebalanced") double totalUnitsRebalanced,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record SupplierOrderMetricInput(
            @JsonProperty("supplier_id") long supplierId,
            @JsonProperty("supplier_code") String supplierCode,
            @JsonProperty("supplier_name") String supplierName,
            @JsonProperty("total_orders") int totalOrders,
            @JsonProperty("completed_orders") int completedOrders,
            @JsonProperty("on_time_orders") int onTimeOrders,
            @JsonProperty("total_ordered_qty") double totalOrderedQty,
            @JsonProperty("total_received_qty") double totalReceivedQty,
            @JsonProperty("lead_times_days") List<Double> leadTimesDays,
            @JsonProperty("price_variance_pct") double priceVariancePct
    ) {}

    public record FastApiSupplierScorecardRequest(List<SupplierOrderMetricInput> suppliers) {}

    public record SupplierScorecardItem(
            @JsonProperty("supplier_id") long supplierId,
            @JsonProperty("supplier_code") String supplierCode,
            @JsonProperty("supplier_name") String supplierName,
            @JsonProperty("total_orders") int totalOrders,
            @JsonProperty("otif_rate_pct") double otifRatePct,
            @JsonProperty("fill_rate_pct") double fillRatePct,
            @JsonProperty("predicted_lead_time_days") double predictedLeadTimeDays,
            @JsonProperty("lead_time_std_dev") double leadTimeStdDev,
            @JsonProperty("price_stability_score") double priceStabilityScore,
            @JsonProperty("composite_score") double compositeScore,
            String tier,
            String recommendation
    ) {}

    public record SupplierScorecardResult(
            List<SupplierScorecardItem> suppliers,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record AbcXyzSkuInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("category_name") String categoryName,
            @JsonProperty("annual_consumption_value") double annualConsumptionValue,
            @JsonProperty("current_stock_value") double currentStockValue,
            @JsonProperty("daily_demands") List<Double> dailyDemands
    ) {}

    public record FastApiAbcXyzRequest(List<AbcXyzSkuInput> items) {}

    public record AbcXyzItem(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("category_name") String categoryName,
            @JsonProperty("annual_value") double annualValue,
            @JsonProperty("value_share_pct") double valueSharePct,
            @JsonProperty("cumulative_share_pct") double cumulativeSharePct,
            @JsonProperty("demand_cv") double demandCv,
            @JsonProperty("abc_class") String abcClass,
            @JsonProperty("xyz_class") String xyzClass,
            String segment,
            @JsonProperty("recommended_service_level") double recommendedServiceLevel,
            @JsonProperty("cycle_count_frequency") String cycleCountFrequency,
            @JsonProperty("policy_note") String policyNote
    ) {}

    public record AbcXyzResult(
            List<AbcXyzItem> items,
            @JsonProperty("segment_counts") Map<String, Integer> segmentCounts,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record WhatIfSkuInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("available_quantity") double availableQuantity,
            @JsonProperty("incoming_quantity") double incomingQuantity,
            @JsonProperty("avg_daily_demand") double avgDailyDemand,
            @JsonProperty("lead_time_days") int leadTimeDays,
            @JsonProperty("unit_cost") double unitCost
    ) {}

    public record FastApiWhatIfRequest(
            @JsonProperty("demand_multiplier") double demandMultiplier,
            @JsonProperty("lead_time_delta_days") int leadTimeDeltaDays,
            @JsonProperty("horizon_days") int horizonDays,
            List<WhatIfSkuInput> items
    ) {}

    public record WhatIfSkuImpact(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("baseline_days_of_supply") Double baselineDaysOfSupply,
            @JsonProperty("simulated_days_of_supply") Double simulatedDaysOfSupply,
            @JsonProperty("will_stockout") boolean willStockout,
            @JsonProperty("additional_order_qty") double additionalOrderQty,
            @JsonProperty("estimated_budget_impact") double estimatedBudgetImpact,
            @JsonProperty("risk_level") String riskLevel
    ) {}

    public record WhatIfResult(
            @JsonProperty("demand_multiplier") double demandMultiplier,
            @JsonProperty("lead_time_delta_days") int leadTimeDeltaDays,
            @JsonProperty("horizon_days") int horizonDays,
            @JsonProperty("at_risk_sku_count") int atRiskSkuCount,
            @JsonProperty("total_additional_units") double totalAdditionalUnits,
            @JsonProperty("total_budget_impact") double totalBudgetImpact,
            List<WhatIfSkuImpact> impacts,
            String summary,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record ShrinkageEventInput(
            @JsonProperty("event_type") String eventType,
            @JsonProperty("warehouse_id") long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("actor_username") String actorUsername,
            @JsonProperty("variance_quantity") double varianceQuantity,
            @JsonProperty("unit_cost") double unitCost,
            String reason,
            @JsonProperty("occurred_at") String occurredAt
    ) {}

    public record FastApiShrinkageAuditRequest(List<ShrinkageEventInput> events) {}

    public record ShrinkagePatternFinding(
            @JsonProperty("pattern_type") String patternType,
            String severity,
            @JsonProperty("warehouse_id") Long warehouseId,
            @JsonProperty("warehouse_name") String warehouseName,
            String sku,
            @JsonProperty("actor_username") String actorUsername,
            @JsonProperty("occurrence_count") int occurrenceCount,
            @JsonProperty("total_loss_quantity") double totalLossQuantity,
            @JsonProperty("estimated_loss_value") double estimatedLossValue,
            String description,
            String recommendation
    ) {}

    public record ShrinkageAuditResult(
            List<ShrinkagePatternFinding> findings,
            @JsonProperty("total_loss_value") double totalLossValue,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record FastApiExecutiveBriefingRequest(
            String username,
            List<String> roles,
            @JsonProperty("warehouse_scope_label") String warehouseScopeLabel,
            Map<String, Object> metrics
    ) {}

    public record ExecutiveBriefingResult(
            String headline,
            String summary,
            @JsonProperty("priority_bullets") List<String> priorityBullets,
            @JsonProperty("llm_used") boolean llmUsed,
            @JsonProperty("llm_provider") String llmProvider,
            @JsonProperty("generated_at") String generatedAt
    ) {}

    public record ExpectedPoLineInput(
            @JsonProperty("product_id") long productId,
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("remaining_quantity") double remainingQuantity
    ) {}

    public record FastApiReceiptOcrRequest(
            @JsonProperty("image_base64") String imageBase64,
            @JsonProperty("mime_type") String mimeType,
            @JsonProperty("raw_text") String rawText,
            @JsonProperty("po_number") String poNumber,
            @JsonProperty("expected_lines") List<ExpectedPoLineInput> expectedLines
    ) {}

    public record ExtractedReceiptLine(
            String sku,
            @JsonProperty("product_name") String productName,
            @JsonProperty("extracted_quantity") double extractedQuantity,
            @JsonProperty("lot_number") String lotNumber,
            @JsonProperty("expiry_date") String expiryDate,
            @JsonProperty("expected_quantity") Double expectedQuantity,
            @JsonProperty("matched_product_id") Long matchedProductId,
            @JsonProperty("match_status") String matchStatus
    ) {}

    public record ReceiptOcrResult(
            @JsonProperty("po_number") String poNumber,
            List<ExtractedReceiptLine> lines,
            @JsonProperty("discrepancy_count") int discrepancyCount,
            @JsonProperty("extraction_method") String extractionMethod,
            String notes,
            @JsonProperty("generated_at") String generatedAt
    ) {}
}
