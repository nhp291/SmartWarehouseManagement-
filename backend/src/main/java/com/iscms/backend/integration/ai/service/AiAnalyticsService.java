package com.iscms.backend.integration.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.AppException;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ErrorCode;
import com.iscms.backend.common.exception.ForbiddenException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.integration.ai.AiServiceClient;
import com.iscms.backend.integration.ai.dto.AiDtos;
import com.iscms.backend.integration.ai.entity.AiConversation;
import com.iscms.backend.integration.ai.entity.AiInventoryAlert;
import com.iscms.backend.integration.ai.entity.AiMessage;
import com.iscms.backend.integration.ai.entity.AiRecommendation;
import com.iscms.backend.integration.ai.repository.AiConversationRepository;
import com.iscms.backend.integration.ai.repository.AiInventoryAlertRepository;
import com.iscms.backend.integration.ai.repository.AiMessageRepository;
import com.iscms.backend.integration.ai.repository.AiRecommendationRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AiAnalyticsService {

    private static final Set<Integer> ALLOWED_HORIZONS = Set.of(7, 14, 30);
    private static final Set<String> ALLOWED_ALERT_STATUSES = Set.of("OPEN", "ACKNOWLEDGED", "RESOLVED", "DISMISSED");

    private final AiServiceClient aiServiceClient;
    private final AiRecommendationRepository recommendationRepository;
    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final AiInventoryAlertRepository alertRepository;
    private final NamedParameterJdbcTemplate jdbc;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public AiDtos.AiOverviewResponse getOverview(UserPrincipal actor) {
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);

        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("warehouse_id", restrictedWh, params);

        Long openTotal = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN'" + whClause, params, Long.class);
        Long criticalCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN' AND severity IN ('CRITICAL', 'HIGH')" + whClause,
                params, Long.class);
        Long stockRiskCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN' AND alert_type IN ('OUT_OF_STOCK', 'LOW_STOCK')" + whClause,
                params, Long.class);
        Long overstockOrSlowCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN' AND alert_type IN ('OVERSTOCK', 'SLOW_MOVING')" + whClause,
                params, Long.class);

        Map<String, Long> breakdown = new LinkedHashMap<>();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT alert_type, COUNT(*) AS cnt FROM ai_inventory_alerts WHERE status = 'OPEN'" + whClause + " GROUP BY alert_type",
                params
        );
        for (Map<String, Object> r : rows) {
            breakdown.put(String.valueOf(r.get("alert_type")), ((Number) r.get("cnt")).longValue());
        }

        long latestReorderCount = 0L;
        Page<AiRecommendation> latestReorderPage = recommendationRepository
                .findByRecommendationTypeOrderByCreatedAtDesc("REORDER", PageRequest.of(0, 1));
        if (!latestReorderPage.isEmpty()) {
            try {
                AiDtos.ReorderResult parsed = objectMapper.readValue(
                        latestReorderPage.getContent().get(0).getPayloadJson(),
                        AiDtos.ReorderResult.class
                );
                latestReorderCount = parsed.recommendations() != null ? parsed.recommendations().size() : 0L;
            } catch (JsonProcessingException ignored) {
                latestReorderCount = 0L;
            }
        }

        Long totalForecastRuns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_recommendations WHERE recommendation_type = 'FORECAST'" + whClause,
                params, Long.class);

        Instant lastAnalysisAt = recommendationRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 1))
                .getContent()
                .stream()
                .findFirst()
                .map(AiRecommendation::getCreatedAt)
                .orElse(null);

        PageResponse<AiDtos.AiInventoryAlertItem> recentPage = listAlerts(
                "OPEN", null, null, null, actor, PageRequest.of(0, 6)
        );

        return new AiDtos.AiOverviewResponse(
                openTotal != null ? openTotal : 0L,
                criticalCount != null ? criticalCount : 0L,
                stockRiskCount != null ? stockRiskCount : 0L,
                overstockOrSlowCount != null ? overstockOrSlowCount : 0L,
                latestReorderCount,
                totalForecastRuns != null ? totalForecastRuns : 0L,
                lastAnalysisAt,
                breakdown,
                recentPage.items()
        );
    }

    @Transactional
    public AiDtos.ForecastResult forecastDemand(AiDtos.DemandForecastRequest request, UserPrincipal actor) {
        int horizon = request.horizonDays() == null ? 7 : request.horizonDays();
        if (!ALLOWED_HORIZONS.contains(horizon)) {
            throw new BusinessException("horizonDays must be one of 7, 14, or 30");
        }
        MasterDataQueryService.ProductSummary product = masterDataQueryService.getProduct(request.productId());
        List<Long> scopedWh = resolveWarehouseFilter(request.warehouseId(), actor);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("productId", product.id())
                .addValue("since", Timestamp.from(Instant.now().minus(90, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("warehouse_id", scopedWh, params);

        // Only completed/valid ledger movements are included (no draft or cancelled orders)
        List<AiDtos.DailyDemandPoint> history = jdbc.query(
                "SELECT DATE(movement_at) AS dt, COALESCE(SUM(ABS(quantity_delta)), 0) AS qty " +
                        "FROM stock_movements " +
                        "WHERE product_id = :productId " +
                        "AND movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT', 'ADJUSTMENT_OUT') " +
                        "AND movement_at >= :since " + whClause +
                        " GROUP BY DATE(movement_at) ORDER BY dt ASC",
                params,
                (rs, rowNum) -> new AiDtos.DailyDemandPoint(
                        rs.getString("dt"),
                        rs.getDouble("qty")
                )
        );

        Double categoryAvg = null;
        if (history.isEmpty() && product.categoryId() != null) {
            MapSqlParameterSource catParams = new MapSqlParameterSource()
                    .addValue("catId", product.categoryId())
                    .addValue("since", Timestamp.from(Instant.now().minus(60, ChronoUnit.DAYS)));
            String catWh = buildWarehouseClause("sm.warehouse_id", scopedWh, catParams);
            Double catTotal = jdbc.queryForObject(
                    "SELECT COALESCE(AVG(prod_daily), 0) FROM (" +
                            "  SELECT sm.product_id, SUM(ABS(sm.quantity_delta)) / 60.0 AS prod_daily " +
                            "  FROM stock_movements sm JOIN products p ON p.id = sm.product_id " +
                            "  WHERE p.category_id = :catId AND sm.movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') " +
                            "    AND sm.movement_at >= :since " + catWh +
                            "  GROUP BY sm.product_id" +
                            ") t",
                    catParams, Double.class
            );
            if (catTotal != null && catTotal > 0.0) {
                categoryAvg = Math.round(catTotal * 1000.0) / 1000.0;
            }
        }

        AiDtos.ForecastResult result = aiServiceClient.forecast(new AiDtos.FastApiForecastRequest(
                product.id(),
                product.sku(),
                product.name(),
                request.warehouseId(),
                horizon,
                history,
                categoryAvg
        ));

        validateForecastOutput(result, product.id());

        saveRecommendation(
                "FORECAST",
                product.id(),
                request.warehouseId(),
                horizon,
                BigDecimal.valueOf(result.predictedTotalDemand()).setScale(3, RoundingMode.HALF_UP),
                null,
                BigDecimal.valueOf(result.confidenceScore()).setScale(2, RoundingMode.HALF_UP),
                result,
                actor.getUsername()
        );

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_FORECAST_REQUEST,
                actor.getId(),
                actor.getUsername(),
                "PRODUCT",
                String.valueOf(product.id()),
                "AI demand forecast for " + product.sku() + " (" + horizon + " days)"
        ));
        return result;
    }

    @Transactional
    public AiDtos.ReorderResult getReorderRecommendations(AiDtos.ReorderScanRequest request, UserPrincipal actor) {
        Long warehouseId = request != null ? request.warehouseId() : null;
        int lookbackDays = (request != null && request.lookbackDays() != null && request.lookbackDays() > 0)
                ? Math.min(request.lookbackDays(), 365) : 30;
        int reviewPeriodDays = (request != null && request.reviewPeriodDays() != null && request.reviewPeriodDays() > 0)
                ? Math.min(request.reviewPeriodDays(), 90) : 14;
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);

        Map<Long, SupplierInfo> latestSuppliers = loadLatestSupplierByProduct();
        Map<Long, SupplierLeadTimeStats> supplierLeadTimes = loadSupplierLeadTimeStats();
        Map<String, Double> incomingByProdWh = loadIncomingPoQuantities(scopedWh);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(lookbackDays, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("w.id", scopedWh, params);

        List<AiDtos.ReorderCandidateInput> candidates = jdbc.query(
                "SELECT p.id AS product_id, p.sku, p.name AS product_name, u.code AS unit_code, p.purchase_price, " +
                        "w.id AS warehouse_id, w.name AS warehouse_name, " +
                        "COALESCE(sb_agg.on_hand_qty, 0) AS on_hand_qty, " +
                        "COALESCE(sb_agg.reserved_qty, 0) AS reserved_qty, " +
                        "GREATEST(0, COALESCE(sb_agg.on_hand_qty, 0) - COALESCE(sb_agg.reserved_qty, 0)) AS available_qty, " +
                        "p.min_stock_level, COALESCE(sm_agg.outbound_qty, 0) AS outbound_qty " +
                        "FROM products p " +
                        "LEFT JOIN units u ON u.id = p.unit_id " +
                        "CROSS JOIN warehouses w " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, " +
                        "                  SUM(quantity_on_hand) AS on_hand_qty, " +
                        "                  SUM(quantity_reserved) AS reserved_qty " +
                        "           FROM stock_balances GROUP BY product_id, warehouse_id) sb_agg " +
                        "  ON sb_agg.product_id = p.id AND sb_agg.warehouse_id = w.id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(ABS(quantity_delta)) AS outbound_qty " +
                        "           FROM stock_movements " +
                        "           WHERE movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') AND movement_at >= :since " +
                        "           GROUP BY product_id, warehouse_id) sm_agg " +
                        "  ON sm_agg.product_id = p.id AND sm_agg.warehouse_id = w.id " +
                        "WHERE p.status = 'ACTIVE' AND w.status = 'ACTIVE' " + whClause +
                        " AND (p.min_stock_level > 0 OR COALESCE(sb_agg.on_hand_qty, 0) > 0 OR COALESCE(sm_agg.outbound_qty, 0) > 0) " +
                        "ORDER BY available_qty ASC, p.id ASC LIMIT 200",
                params,
                (rs, rowNum) -> {
                    long productId = rs.getLong("product_id");
                    long whId = rs.getLong("warehouse_id");
                    SupplierInfo supplier = latestSuppliers.get(productId);
                    SupplierLeadTimeStats ltStats = supplier != null ? supplierLeadTimes.get(supplier.supplierId()) : null;
                    int leadTime = ltStats != null ? Math.max(1, (int) Math.round(ltStats.avgDays())) : 5;
                    Double ltStd = ltStats != null ? ltStats.stdDev() : 1.0;
                    double avgDailyDemand = rs.getDouble("outbound_qty") / lookbackDays;
                    double minStock = rs.getDouble("min_stock_level");
                    double incoming = incomingByProdWh.getOrDefault(productId + ":" + whId, 0.0);
                    double unitCost = rs.getDouble("purchase_price");
                    return new AiDtos.ReorderCandidateInput(
                            productId,
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            whId,
                            rs.getString("warehouse_name"),
                            rs.getString("unit_code"),
                            Math.max(0.0, rs.getDouble("on_hand_qty")),
                            Math.max(0.0, rs.getDouble("reserved_qty")),
                            Math.max(0.0, rs.getDouble("available_qty")),
                            incoming,
                            minStock,
                            null,
                            leadTime,
                            ltStd,
                            avgDailyDemand,
                            avgDailyDemand * 0.35,
                            0.95,
                            unitCost > 0 ? unitCost : null,
                            null,
                            null,
                            avgDailyDemand * (leadTime + reviewPeriodDays),
                            supplier != null ? supplier.supplierId() : null,
                            supplier != null ? supplier.supplierName() : null
                    );
                }
        );

        AiDtos.ReorderResult result = aiServiceClient.reorderRecommendations(
                new AiDtos.FastApiReorderRequest(reviewPeriodDays, candidates)
        );
        validateReorderOutput(result, candidates);

        double totalRecommended = result.recommendations().stream()
                .mapToDouble(AiDtos.ReorderRecommendationItem::recommendedOrderQuantity)
                .sum();
        saveRecommendation(
                "REORDER",
                null,
                warehouseId,
                lookbackDays,
                null,
                BigDecimal.valueOf(totalRecommended).setScale(3, RoundingMode.HALF_UP),
                null,
                result,
                actor.getUsername()
        );

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_REORDER_REQUEST,
                actor.getId(),
                actor.getUsername(),
                "WAREHOUSE",
                warehouseId != null ? String.valueOf(warehouseId) : "ALL",
                "AI reorder scan evaluated " + candidates.size() + " candidates, generated " + result.recommendations().size() + " suggestions"
        ));
        return result;
    }

    @Transactional
    public AiDtos.AnomalyResult detectAnomalies(AiDtos.AnomalyScanRequest request, UserPrincipal actor) {
        Long warehouseId = request != null ? request.warehouseId() : null;
        int lookbackDays = (request != null && request.lookbackDays() != null && request.lookbackDays() > 0)
                ? Math.min(request.lookbackDays(), 365) : 30;
        int slowMovingDays = (request != null && request.slowMovingDays() != null && request.slowMovingDays() > 0)
                ? Math.min(request.slowMovingDays(), 365) : 30;
        int overstockDays = (request != null && request.overstockDays() != null && request.overstockDays() > 14)
                ? Math.min(request.overstockDays(), 365) : 60;
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);

        MapSqlParameterSource moveParams = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(lookbackDays, ChronoUnit.DAYS)));
        String moveWhClause = buildWarehouseClause("sm.warehouse_id", scopedWh, moveParams);

        List<AiDtos.MovementInput> movements = jdbc.query(
                "SELECT sm.id, sm.product_id, p.sku, p.name AS product_name, sm.warehouse_id, w.name AS warehouse_name, " +
                        "sm.movement_type, ABS(sm.quantity_delta) AS qty, sm.movement_at " +
                        "FROM stock_movements sm " +
                        "JOIN products p ON p.id = sm.product_id " +
                        "JOIN warehouses w ON w.id = sm.warehouse_id " +
                        "WHERE sm.movement_at >= :since " + moveWhClause +
                        " ORDER BY sm.movement_at DESC LIMIT 500",
                moveParams,
                (rs, rowNum) -> new AiDtos.MovementInput(
                        rs.getLong("id"),
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getLong("warehouse_id"),
                        rs.getString("warehouse_name"),
                        rs.getString("movement_type"),
                        rs.getDouble("qty"),
                        rs.getTimestamp("movement_at").toInstant().toString()
                )
        );

        MapSqlParameterSource slowParams = new MapSqlParameterSource()
                .addValue("slowMovingDays", slowMovingDays);
        String slowWhClause = buildWarehouseClause("sb.warehouse_id", scopedWh, slowParams);

        List<AiDtos.SlowMovingInput> slowMoving = jdbc.query(
                "SELECT sb.product_id, p.sku, p.name AS product_name, sb.warehouse_id, w.name AS warehouse_name, " +
                        "SUM(sb.quantity_on_hand) AS on_hand, p.min_stock_level, " +
                        "COALESCE(TIMESTAMPDIFF(DAY, MAX(out_sm.last_out), UTC_TIMESTAMP(6)), " +
                        "         TIMESTAMPDIFF(DAY, MIN(sb.created_at), UTC_TIMESTAMP(6))) AS days_idle " +
                        "FROM stock_balances sb " +
                        "JOIN products p ON p.id = sb.product_id " +
                        "JOIN warehouses w ON w.id = sb.warehouse_id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, MAX(movement_at) AS last_out " +
                        "           FROM stock_movements WHERE movement_type = 'OUTBOUND_ISSUE' " +
                        "           GROUP BY product_id, warehouse_id) out_sm " +
                        "  ON out_sm.product_id = sb.product_id AND out_sm.warehouse_id = sb.warehouse_id " +
                        "WHERE p.status = 'ACTIVE' " + slowWhClause +
                        " GROUP BY sb.product_id, p.sku, p.name, sb.warehouse_id, w.name, p.min_stock_level " +
                        "HAVING SUM(sb.quantity_on_hand) > 0 AND days_idle >= :slowMovingDays " +
                        "ORDER BY days_idle DESC LIMIT 100",
                slowParams,
                (rs, rowNum) -> new AiDtos.SlowMovingInput(
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getLong("warehouse_id"),
                        rs.getString("warehouse_name"),
                        rs.getDouble("on_hand"),
                        rs.getDouble("min_stock_level"),
                        0.0,
                        Math.max(0, rs.getInt("days_idle"))
                )
        );

        MapSqlParameterSource stockParams = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(lookbackDays, ChronoUnit.DAYS)));
        String stockWhClause = buildWarehouseClause("w.id", scopedWh, stockParams);

        List<AiDtos.StockStatusInput> stockItems = jdbc.query(
                "SELECT p.id AS product_id, p.sku, p.name AS product_name, w.id AS warehouse_id, w.name AS warehouse_name, " +
                        "COALESCE(sb_agg.on_hand, 0) AS on_hand, COALESCE(sb_agg.reserved, 0) AS reserved, " +
                        "GREATEST(0, COALESCE(sb_agg.on_hand, 0) - COALESCE(sb_agg.reserved, 0)) AS available, " +
                        "p.min_stock_level, COALESCE(sm_agg.out_qty, 0) AS out_qty " +
                        "FROM products p " +
                        "CROSS JOIN warehouses w " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(quantity_on_hand) AS on_hand, SUM(quantity_reserved) AS reserved " +
                        "           FROM stock_balances GROUP BY product_id, warehouse_id) sb_agg " +
                        "  ON sb_agg.product_id = p.id AND sb_agg.warehouse_id = w.id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(ABS(quantity_delta)) AS out_qty " +
                        "           FROM stock_movements WHERE movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') " +
                        "           AND movement_at >= :since GROUP BY product_id, warehouse_id) sm_agg " +
                        "  ON sm_agg.product_id = p.id AND sm_agg.warehouse_id = w.id " +
                        "WHERE p.status = 'ACTIVE' AND w.status = 'ACTIVE' " + stockWhClause +
                        " AND (p.min_stock_level > 0 OR COALESCE(sb_agg.on_hand, 0) > 0 OR COALESCE(sm_agg.out_qty, 0) > 0) " +
                        "LIMIT 300",
                stockParams,
                (rs, rowNum) -> new AiDtos.StockStatusInput(
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getLong("warehouse_id"),
                        rs.getString("warehouse_name"),
                        Math.max(0.0, rs.getDouble("on_hand")),
                        Math.max(0.0, rs.getDouble("reserved")),
                        Math.max(0.0, rs.getDouble("available")),
                        Math.max(0.0, rs.getDouble("min_stock_level")),
                        Math.max(0.0, rs.getDouble("out_qty") / lookbackDays)
                )
        );

        List<AiDtos.ProductDailyDemandInput> demandSeries = loadProductDailyDemandSeries(scopedWh, lookbackDays);

        AiDtos.AnomalyResult result = aiServiceClient.detectAnomalies(new AiDtos.FastApiAnomalyRequest(
                movements, slowMoving, stockItems, demandSeries, slowMovingDays, overstockDays
        ));
        validateAnomalyOutput(result);

        upsertInventoryAlerts(result.anomalies());

        saveRecommendation(
                "ANOMALY",
                null,
                warehouseId,
                lookbackDays,
                null,
                null,
                null,
                result,
                actor.getUsername()
        );

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_ANOMALY_SCAN,
                actor.getId(),
                actor.getUsername(),
                "WAREHOUSE",
                warehouseId != null ? String.valueOf(warehouseId) : "ALL",
                "AI anomaly scan analyzed " + movements.size() + " movements, detected " + result.anomalies().size() + " findings"
        ));
        return result;
    }

    @Transactional(readOnly = true)
    public PageResponse<AiDtos.AiInventoryAlertItem> listAlerts(
            String status,
            String severity,
            String alertType,
            Long warehouseId,
            UserPrincipal actor,
            Pageable pageable
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        Specification<AiInventoryAlert> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(status)) {
                predicates.add(cb.equal(root.get("status"), status.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(severity)) {
                predicates.add(cb.equal(root.get("severity"), severity.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(alertType)) {
                predicates.add(cb.equal(root.get("alertType"), alertType.trim().toUpperCase(Locale.ROOT)));
            }
            if (scopedWh != null && !scopedWh.isEmpty()) {
                predicates.add(root.get("warehouseId").in(scopedWh));
            }
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(cb.desc(root.get("detectedAt")), cb.desc(root.get("id")));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };

        return PageResponse.from(alertRepository.findAll(spec, pageable).map(this::toAlertItem));
    }

    @Transactional
    public AiDtos.AiInventoryAlertItem updateAlertStatus(
            Long alertId,
            AiDtos.UpdateAlertStatusRequest request,
            UserPrincipal actor
    ) {
        String normalized = request.status().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ALERT_STATUSES.contains(normalized)) {
            throw new BusinessException("Alert status must be one of OPEN, ACKNOWLEDGED, RESOLVED, DISMISSED");
        }
        AiInventoryAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("AI alert not found: " + alertId));
        warehouseScopeService.assertCanAccessWarehouse(actor, alert.getWarehouseId());

        String oldStatus = alert.getStatus();
        Instant now = Instant.now();
        alert.setStatus(normalized);
        alert.setHandledBy(actor.getUsername());
        alert.setHandledAt(now);
        alert.setUpdatedAt(now);
        AiInventoryAlert saved = alertRepository.save(alert);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_ALERT_STATUS_CHANGE,
                actor.getId(),
                actor.getUsername(),
                "AI_INVENTORY_ALERT",
                String.valueOf(saved.getId()),
                "Alert #" + saved.getId() + " (" + saved.getSku() + ") status " + oldStatus + " -> " + normalized
        ));
        return toAlertItem(saved);
    }

    @Transactional
    public AiDtos.AssistantResult askAssistant(AiDtos.AssistantQueryRequest request, UserPrincipal actor) {
        List<Long> scopedWh = resolveWarehouseFilter(request.warehouseId(), actor);
        Set<String> perms = actor.getPermissionCodes();

        List<String> allowedScopes = new ArrayList<>();
        List<String> deniedScopes = new ArrayList<>();
        List<String> keywords = extractKeywords(request.question());

        Map<String, Object> inventorySummary = Map.of();
        if (perms.contains("INVENTORY_READ")) {
            allowedScopes.add("INVENTORY");
            inventorySummary = buildInventorySummary(scopedWh, keywords);
        } else {
            deniedScopes.add("INVENTORY");
        }

        Map<String, Object> purchaseSummary = Map.of();
        if (perms.contains("PURCHASE_READ")) {
            allowedScopes.add("PURCHASE");
            purchaseSummary = buildPurchaseSummary(scopedWh, keywords);
        } else {
            deniedScopes.add("PURCHASE");
        }

        Map<String, Object> salesSummary = Map.of();
        if (perms.contains("SALES_READ")) {
            allowedScopes.add("SALES");
            salesSummary = buildSalesSummary(scopedWh);
        } else {
            deniedScopes.add("SALES");
        }

        Map<String, Object> reportSummary = Map.of();
        if (perms.contains("REPORT_READ")) {
            allowedScopes.add("REPORT");
            reportSummary = buildReportSummary(scopedWh);
        } else {
            deniedScopes.add("REPORT");
        }

        // Load or create user-owned conversation & recent message turns
        AiConversation conversation = resolveOrCreateConversation(request, actor);
        List<AiDtos.ChatHistoryTurn> priorTurns = messageRepository
                .findByConversationIdOrderByCreatedAtAscIdAsc(conversation.getId())
                .stream()
                .map(m -> new AiDtos.ChatHistoryTurn(m.getRole(), m.getContent()))
                .toList();

        String scopeLabel = request.warehouseId() != null
                ? "Kho #" + request.warehouseId()
                : (scopedWh.isEmpty() ? "Toàn hệ thống" : "Các kho được phân công (" + scopedWh.size() + " kho)");

        AiDtos.AssistantResult result = aiServiceClient.askAssistant(new AiDtos.FastApiAssistantRequest(
                request.question(),
                allowedScopes,
                deniedScopes,
                inventorySummary,
                purchaseSummary,
                salesSummary,
                reportSummary,
                Map.of(),
                Map.of(),
                Map.of(),
                priorTurns,
                scopeLabel
        ));

        Instant now = Instant.now();
        saveChatTurn(conversation.getId(), "USER", request.question(), null, allowedScopes, deniedScopes, null, now);
        saveChatTurn(
                conversation.getId(),
                "ASSISTANT",
                result.answer(),
                result.intent(),
                result.usedScopes(),
                result.deniedScopes(),
                buildMessageMetadataJson(result),
                now.plusMillis(1)
        );
        conversation.setUpdatedAt(now);
        conversationRepository.save(conversation);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_ASSISTANT_QUERY,
                actor.getId(),
                actor.getUsername(),
                "AI_ASSISTANT",
                request.warehouseId() != null ? String.valueOf(request.warehouseId()) : "GLOBAL",
                "AI assistant query in conversation #" + conversation.getId() + " using scopes=" + allowedScopes
        ));
        return result.withConversation(conversation.getId(), conversation.getTitle());
    }

    @Transactional(readOnly = true)
    public PageResponse<AiDtos.AiConversationItem> listConversations(UserPrincipal actor, Pageable pageable) {
        return PageResponse.from(
                conversationRepository.findByUserIdOrderByUpdatedAtDesc(actor.getId(), pageable)
                        .map(c -> new AiDtos.AiConversationItem(
                                c.getId(), c.getTitle(), c.getWarehouseId(), c.getCreatedAt(), c.getUpdatedAt()
                        ))
        );
    }

    @Transactional(readOnly = true)
    public List<AiDtos.AiMessageItem> getConversationMessages(Long conversationId, UserPrincipal actor) {
        AiConversation conversation = requireOwnedConversation(conversationId, actor);
        return messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(conversation.getId())
                .stream()
                .map(this::toMessageItem)
                .toList();
    }

    @Transactional
    public void deleteConversation(Long conversationId, UserPrincipal actor) {
        AiConversation conversation = requireOwnedConversation(conversationId, actor);
        messageRepository.deleteByConversationId(conversation.getId());
        conversationRepository.delete(conversation);

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_CONVERSATION_DELETE,
                actor.getId(),
                actor.getUsername(),
                "AI_CONVERSATION",
                String.valueOf(conversationId),
                "Deleted AI conversation #" + conversationId
        ));
    }

    @Transactional(readOnly = true)
    public PageResponse<AiDtos.AiRecommendationHistoryItem> listHistory(
            String recommendationType,
            UserPrincipal actor,
            Pageable pageable
    ) {
        List<Long> restrictedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        Specification<AiRecommendation> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(recommendationType)) {
                predicates.add(cb.equal(root.get("recommendationType"), recommendationType.trim().toUpperCase()));
            }
            if (!restrictedWh.isEmpty()) {
                predicates.add(root.get("warehouseId").in(restrictedWh));
            }
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(cb.desc(root.get("createdAt")));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        Page<AiRecommendation> page = recommendationRepository.findAll(spec, pageable);

        return PageResponse.from(page.map(r -> new AiDtos.AiRecommendationHistoryItem(
                r.getId(),
                r.getRecommendationType(),
                r.getProductId(),
                r.getWarehouseId(),
                r.getHorizonDays(),
                r.getPredictedDemand(),
                r.getRecommendedQty(),
                r.getConfidenceScore(),
                r.getPayloadJson(),
                r.getRequestedBy(),
                r.getCreatedAt()
        )));
    }

    private AiConversation resolveOrCreateConversation(AiDtos.AssistantQueryRequest request, UserPrincipal actor) {
        if (request.conversationId() != null) {
            return requireOwnedConversation(request.conversationId(), actor);
        }
        AiConversation conv = new AiConversation();
        conv.setUserId(actor.getId());
        String rawTitle = request.question().trim().replaceAll("\\s+", " ");
        conv.setTitle(rawTitle.length() > 90 ? rawTitle.substring(0, 87) + "..." : rawTitle);
        conv.setWarehouseId(request.warehouseId());
        Instant now = Instant.now();
        conv.setCreatedAt(now);
        conv.setUpdatedAt(now);
        return conversationRepository.save(conv);
    }

    private AiConversation requireOwnedConversation(Long conversationId, UserPrincipal actor) {
        AiConversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("AI conversation not found: " + conversationId));
        if (!conv.getUserId().equals(actor.getId())) {
            throw new ForbiddenException("You do not have permission to access another user's conversation");
        }
        return conv;
    }

    private void saveChatTurn(
            Long conversationId,
            String role,
            String content,
            String intent,
            List<String> usedScopes,
            List<String> deniedScopes,
            String metadataJson,
            Instant createdAt
    ) {
        AiMessage msg = new AiMessage();
        msg.setConversationId(conversationId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setIntent(intent);
        msg.setUsedScopes(usedScopes != null ? String.join(",", usedScopes) : "");
        msg.setDeniedScopes(deniedScopes != null ? String.join(",", deniedScopes) : "");
        msg.setMetadataJson(metadataJson);
        msg.setCreatedAt(createdAt);
        messageRepository.save(msg);
    }

    private String buildMessageMetadataJson(AiDtos.AssistantResult result) {
        try {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("suggestions", result.suggestions() != null ? result.suggestions() : List.of());
            meta.put("dataTables", result.dataTables() != null ? result.dataTables() : List.of());
            meta.put("proposedActions", result.proposedActions() != null ? result.proposedActions() : List.of());
            meta.put("llmUsed", Boolean.TRUE.equals(result.llmUsed()));
            meta.put("llmProvider", result.llmProvider());
            return objectMapper.writeValueAsString(meta);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private AiDtos.AiMessageItem toMessageItem(AiMessage m) {
        List<String> used = StringUtils.hasText(m.getUsedScopes())
                ? Arrays.asList(m.getUsedScopes().split(",")) : List.of();
        List<String> denied = StringUtils.hasText(m.getDeniedScopes())
                ? Arrays.asList(m.getDeniedScopes().split(",")) : List.of();
        List<String> suggestions = List.of();
        List<AiDtos.AssistantTableBlock> tables = List.of();
        List<AiDtos.AssistantAction> actions = List.of();
        Boolean llmUsed = false;
        String llmProvider = null;

        if (StringUtils.hasText(m.getMetadataJson())) {
            try {
                Map<String, Object> meta = objectMapper.readValue(m.getMetadataJson(), new TypeReference<>() {});
                suggestions = objectMapper.convertValue(meta.getOrDefault("suggestions", List.of()), new TypeReference<>() {});
                tables = objectMapper.convertValue(meta.getOrDefault("dataTables", List.of()), new TypeReference<>() {});
                actions = objectMapper.convertValue(meta.getOrDefault("proposedActions", List.of()), new TypeReference<>() {});
                Object usedFlag = meta.get("llmUsed");
                llmUsed = usedFlag instanceof Boolean b ? b : Boolean.FALSE;
                Object prov = meta.get("llmProvider");
                llmProvider = prov != null ? String.valueOf(prov) : null;
            } catch (Exception ignored) {
                // Keep empty metadata safely
            }
        }
        return new AiDtos.AiMessageItem(
                m.getId(), m.getConversationId(), m.getRole(), m.getContent(),
                m.getIntent(), used, denied, suggestions, tables, actions, llmUsed, llmProvider, m.getCreatedAt()
        );
    }

    private void upsertInventoryAlerts(List<AiDtos.AnomalyFinding> findings) {
        if (findings == null || findings.isEmpty()) {
            return;
        }
        Instant now = Instant.now();
        for (AiDtos.AnomalyFinding f : findings) {
            AiInventoryAlert alert = alertRepository
                    .findFirstByProductIdAndWarehouseIdAndAlertTypeAndStatusOrderByDetectedAtDesc(
                            f.productId(), f.warehouseId(), f.anomalyType(), "OPEN"
                    )
                    .orElseGet(() -> {
                        AiInventoryAlert created = new AiInventoryAlert();
                        created.setProductId(f.productId());
                        created.setWarehouseId(f.warehouseId());
                        created.setAlertType(f.anomalyType());
                        created.setStatus("OPEN");
                        created.setCreatedAt(now);
                        return created;
                    });
            alert.setSku(f.sku());
            alert.setProductName(StringUtils.hasText(f.productName()) ? f.productName() : f.sku());
            alert.setWarehouseName(StringUtils.hasText(f.warehouseName()) ? f.warehouseName() : "Kho #" + f.warehouseId());
            alert.setSeverity(f.severity());
            alert.setActualValue(BigDecimal.valueOf(f.metricValue()).setScale(3, RoundingMode.HALF_UP));
            alert.setExpectedValue(f.expectedValue() != null
                    ? BigDecimal.valueOf(f.expectedValue()).setScale(3, RoundingMode.HALF_UP) : null);
            alert.setDescription(f.description());
            alert.setRecommendation(f.recommendation());
            alert.setDetectedAt(now);
            alert.setUpdatedAt(now);
            alertRepository.save(alert);
        }
    }

    private AiDtos.AiInventoryAlertItem toAlertItem(AiInventoryAlert a) {
        return new AiDtos.AiInventoryAlertItem(
                a.getId(), a.getProductId(), a.getSku(), a.getProductName(),
                a.getWarehouseId(), a.getWarehouseName(), a.getAlertType(), a.getSeverity(),
                a.getActualValue(), a.getExpectedValue(), a.getDescription(), a.getRecommendation(),
                a.getStatus(), a.getHandledBy(), a.getHandledAt(), a.getDetectedAt()
        );
    }

    private Map<String, Object> buildInventorySummary(List<Long> scopedWh, List<String> keywords) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String sbWhClause = buildWarehouseClause("sb.warehouse_id", scopedWh, params);
        String whJoinFilter = scopedWh.isEmpty() ? "" : "AND sb.warehouse_id IN (:whIds)";
        String activeWhFilter = scopedWh.isEmpty() ? "" : "AND w.id IN (:whIds)";

        BigDecimal totalOnHand = jdbc.queryForObject(
                "SELECT COALESCE(SUM(sb.quantity_on_hand), 0) FROM stock_balances sb WHERE 1=1" + sbWhClause,
                params, BigDecimal.class);
        BigDecimal totalAvailable = jdbc.queryForObject(
                "SELECT COALESCE(SUM(GREATEST(0, sb.quantity_on_hand - sb.quantity_reserved)), 0) FROM stock_balances sb WHERE 1=1" + sbWhClause,
                params, BigDecimal.class);
        Long lowStockCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT p.id, COALESCE(SUM(GREATEST(0, sb.quantity_on_hand - sb.quantity_reserved)), 0) AS qty, p.min_stock_level
                    FROM products p
                    LEFT JOIN stock_balances sb ON sb.product_id = p.id %s
                    WHERE p.status = 'ACTIVE' AND p.min_stock_level > 0
                    GROUP BY p.id, p.min_stock_level
                    HAVING qty > 0 AND qty <= p.min_stock_level
                ) t
                """.formatted(whJoinFilter), params, Long.class);
        Long outOfStockCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT p.id, COALESCE(SUM(GREATEST(0, sb.quantity_on_hand - sb.quantity_reserved)), 0) AS qty
                    FROM products p
                    LEFT JOIN stock_balances sb ON sb.product_id = p.id %s
                    WHERE p.status = 'ACTIVE'
                    GROUP BY p.id
                    HAVING qty <= 0
                ) t
                """.formatted(whJoinFilter), params, Long.class);

        List<Map<String, Object>> lowStockItems = jdbc.queryForList("""
                SELECT p.sku, p.name AS product_name, w.name AS warehouse_name,
                       GREATEST(0, COALESCE(SUM(sb.quantity_on_hand - sb.quantity_reserved), 0)) AS available,
                       p.min_stock_level
                FROM products p
                CROSS JOIN warehouses w
                LEFT JOIN stock_balances sb ON sb.product_id = p.id AND sb.warehouse_id = w.id
                WHERE p.status = 'ACTIVE' AND w.status = 'ACTIVE' AND p.min_stock_level > 0 %s
                GROUP BY p.id, p.sku, p.name, w.id, w.name, p.min_stock_level
                HAVING available <= p.min_stock_level
                ORDER BY available ASC
                LIMIT 12
                """.formatted(activeWhFilter), params);

        List<Map<String, Object>> slowMovingItems = jdbc.queryForList("""
                SELECT p.sku, p.name AS product_name, w.name AS warehouse_name,
                       SUM(sb.quantity_on_hand) AS on_hand,
                       COALESCE(TIMESTAMPDIFF(DAY, MAX(out_sm.last_out), UTC_TIMESTAMP(6)),
                                TIMESTAMPDIFF(DAY, MIN(sb.created_at), UTC_TIMESTAMP(6))) AS days_idle
                FROM stock_balances sb
                JOIN products p ON p.id = sb.product_id
                JOIN warehouses w ON w.id = sb.warehouse_id
                LEFT JOIN (SELECT product_id, warehouse_id, MAX(movement_at) AS last_out
                           FROM stock_movements WHERE movement_type = 'OUTBOUND_ISSUE'
                           GROUP BY product_id, warehouse_id) out_sm
                  ON out_sm.product_id = sb.product_id AND out_sm.warehouse_id = sb.warehouse_id
                WHERE p.status = 'ACTIVE' %s
                GROUP BY p.id, p.sku, p.name, w.id, w.name
                HAVING on_hand > 0 AND days_idle >= 30
                ORDER BY days_idle DESC
                LIMIT 10
                """.formatted(sbWhClause), params);

        List<Map<String, Object>> matchedProducts = new ArrayList<>();
        if (!keywords.isEmpty()) {
            for (String kw : keywords.stream().limit(3).toList()) {
                MapSqlParameterSource kwParams = new MapSqlParameterSource(params.getValues());
                kwParams.addValue("kw", "%" + kw + "%");
                List<Map<String, Object>> found = jdbc.queryForList("""
                        SELECT p.sku, p.name AS product_name, w.name AS warehouse_name,
                               COALESCE(SUM(sb.quantity_on_hand), 0) AS on_hand,
                               GREATEST(0, COALESCE(SUM(sb.quantity_on_hand - sb.quantity_reserved), 0)) AS available,
                               p.min_stock_level
                        FROM products p
                        JOIN stock_balances sb ON sb.product_id = p.id
                        JOIN warehouses w ON w.id = sb.warehouse_id
                        WHERE p.status = 'ACTIVE' AND (LOWER(p.sku) LIKE :kw OR LOWER(p.name) LIKE :kw) %s
                        GROUP BY p.id, p.sku, p.name, w.id, w.name, p.min_stock_level
                        ORDER BY available DESC
                        LIMIT 10
                        """.formatted(sbWhClause), kwParams);
                for (Map<String, Object> row : found) {
                    if (matchedProducts.size() < 10) {
                        matchedProducts.add(row);
                    }
                }
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_on_hand", totalOnHand != null ? totalOnHand : BigDecimal.ZERO);
        summary.put("total_available", totalAvailable != null ? totalAvailable : BigDecimal.ZERO);
        summary.put("low_stock_count", lowStockCount != null ? lowStockCount : 0L);
        summary.put("out_of_stock_count", outOfStockCount != null ? outOfStockCount : 0L);
        summary.put("slow_moving_count", slowMovingItems.size());
        summary.put("low_stock_items", lowStockItems);
        summary.put("slow_moving_items", slowMovingItems);
        summary.put("matched_products", matchedProducts);
        return summary;
    }

    private Map<String, Object> buildPurchaseSummary(List<Long> scopedWh, List<String> keywords) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("po.warehouse_id", scopedWh, params);

        Long totalPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders po WHERE 1=1" + whClause, params, Long.class);
        Long pendingPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders po WHERE po.status = 'PENDING'" + whClause, params, Long.class);
        Long approvedPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders po WHERE po.status IN ('APPROVED', 'PARTIALLY_RECEIVED')" + whClause,
                params, Long.class);

        List<Map<String, Object>> pendingList = jdbc.queryForList("""
                SELECT po.po_number, s.name AS supplier_name, w.name AS warehouse_name, po.status, po.total_amount
                FROM purchase_orders po
                JOIN suppliers s ON s.id = po.supplier_id
                JOIN warehouses w ON w.id = po.warehouse_id
                WHERE po.status IN ('PENDING', 'APPROVED', 'PARTIALLY_RECEIVED') %s
                ORDER BY po.id DESC
                LIMIT 10
                """.formatted(whClause), params);

        List<Map<String, Object>> productSuppliers = new ArrayList<>();
        if (!keywords.isEmpty()) {
            for (String kw : keywords.stream().limit(2).toList()) {
                MapSqlParameterSource kwParams = new MapSqlParameterSource(params.getValues());
                kwParams.addValue("kw", "%" + kw + "%");
                List<Map<String, Object>> found = jdbc.queryForList("""
                        SELECT DISTINCT p.sku, p.name AS product_name, s.name AS supplier_name, poi.unit_price
                        FROM purchase_order_items poi
                        JOIN purchase_orders po ON po.id = poi.purchase_order_id
                        JOIN products p ON p.id = poi.product_id
                        JOIN suppliers s ON s.id = po.supplier_id
                        WHERE po.status NOT IN ('CANCELLED', 'REJECTED')
                          AND (LOWER(p.sku) LIKE :kw OR LOWER(p.name) LIKE :kw) %s
                        LIMIT 8
                        """.formatted(whClause), kwParams);
                productSuppliers.addAll(found);
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_pos", totalPos != null ? totalPos : 0L);
        summary.put("pending_pos", pendingPos != null ? pendingPos : 0L);
        summary.put("approved_pos", approvedPos != null ? approvedPos : 0L);
        summary.put("pending_list", pendingList);
        summary.put("product_suppliers", productSuppliers);
        return summary;
    }

    private Map<String, Object> buildSalesSummary(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("so.warehouse_id", scopedWh, params);

        Long totalSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders so WHERE 1=1" + whClause, params, Long.class);
        Long pendingSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders so WHERE so.status = 'PENDING'" + whClause, params, Long.class);
        Long approvedSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders so WHERE so.status IN ('APPROVED', 'PROCESSING')" + whClause,
                params, Long.class);
        Long fulfilledSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders so WHERE so.status IN ('SHIPPED', 'COMPLETED')" + whClause,
                params, Long.class);

        List<Map<String, Object>> openList = jdbc.queryForList("""
                SELECT so.so_number, c.name AS customer_name, w.name AS warehouse_name, so.status, so.order_date
                FROM sales_orders so
                JOIN customers c ON c.id = so.customer_id
                JOIN warehouses w ON w.id = so.warehouse_id
                WHERE so.status IN ('PENDING', 'APPROVED', 'PROCESSING') %s
                ORDER BY so.order_date ASC, so.id DESC
                LIMIT 10
                """.formatted(whClause), params);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_sos", totalSos != null ? totalSos : 0L);
        summary.put("pending_sos", pendingSos != null ? pendingSos : 0L);
        summary.put("approved_sos", approvedSos != null ? approvedSos : 0L);
        summary.put("fulfilled_sos", fulfilledSos != null ? fulfilledSos : 0L);
        summary.put("open_list", openList);
        return summary;
    }

    private Map<String, Object> buildReportSummary(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(30, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("sm.warehouse_id", scopedWh, params);

        Long movementCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_movements sm WHERE sm.movement_at >= :since" + whClause,
                params, Long.class);
        BigDecimal inbound30d = jdbc.queryForObject(
                "SELECT COALESCE(SUM(sm.quantity_delta), 0) FROM stock_movements sm " +
                        "WHERE sm.quantity_delta > 0 AND sm.movement_at >= :since" + whClause,
                params, BigDecimal.class);
        BigDecimal outbound30d = jdbc.queryForObject(
                "SELECT COALESCE(SUM(ABS(sm.quantity_delta)), 0) FROM stock_movements sm " +
                        "WHERE sm.quantity_delta < 0 AND sm.movement_at >= :since" + whClause,
                params, BigDecimal.class);

        List<Map<String, Object>> topSelling = jdbc.queryForList("""
                SELECT p.sku, p.name AS product_name, COALESCE(SUM(ABS(sm.quantity_delta)), 0) AS quantity
                FROM stock_movements sm
                JOIN products p ON p.id = sm.product_id
                WHERE sm.movement_type = 'OUTBOUND_ISSUE' AND sm.movement_at >= :since %s
                GROUP BY p.id, p.sku, p.name
                ORDER BY quantity DESC
                LIMIT 8
                """.formatted(whClause), params);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("movements_30d", movementCount != null ? movementCount : 0L);
        summary.put("inbound_qty_30d", inbound30d != null ? inbound30d : BigDecimal.ZERO);
        summary.put("outbound_qty_30d", outbound30d != null ? outbound30d : BigDecimal.ZERO);
        summary.put("top_selling", topSelling);
        return summary;
    }

    private Map<Long, SupplierInfo> loadLatestSupplierByProduct() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT poi.product_id, po.supplier_id, s.name AS supplier_name " +
                        "FROM purchase_order_items poi " +
                        "JOIN purchase_orders po ON po.id = poi.purchase_order_id " +
                        "JOIN suppliers s ON s.id = po.supplier_id " +
                        "WHERE po.status NOT IN ('CANCELLED', 'REJECTED') " +
                        "ORDER BY po.id DESC",
                new MapSqlParameterSource()
        );
        Map<Long, SupplierInfo> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long productId = ((Number) row.get("product_id")).longValue();
            map.putIfAbsent(productId, new SupplierInfo(
                    ((Number) row.get("supplier_id")).longValue(),
                    String.valueOf(row.get("supplier_name"))
            ));
        }
        return map;
    }

    private Map<String, Double> loadIncomingPoQuantities(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("po.warehouse_id", scopedWh, params);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT poi.product_id, po.warehouse_id, " +
                        "COALESCE(SUM(GREATEST(0, poi.ordered_quantity - poi.received_quantity)), 0) AS incoming_qty " +
                        "FROM purchase_order_items poi " +
                        "JOIN purchase_orders po ON po.id = poi.purchase_order_id " +
                        "WHERE po.status IN ('APPROVED', 'PARTIALLY_RECEIVED') " + whClause +
                        " GROUP BY poi.product_id, po.warehouse_id",
                params
        );
        Map<String, Double> map = new HashMap<>();
        for (Map<String, Object> r : rows) {
            String key = ((Number) r.get("product_id")).longValue() + ":" + ((Number) r.get("warehouse_id")).longValue();
            map.put(key, ((Number) r.get("incoming_qty")).doubleValue());
        }
        return map;
    }

    private List<AiDtos.ProductDailyDemandInput> loadProductDailyDemandSeries(List<Long> scopedWh, int lookbackDays) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(lookbackDays, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("sm.warehouse_id", scopedWh, params);

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT sm.product_id, p.sku, p.name AS product_name, sm.warehouse_id, w.name AS warehouse_name, " +
                        "DATE(sm.movement_at) AS dt, COALESCE(SUM(ABS(sm.quantity_delta)), 0) AS qty " +
                        "FROM stock_movements sm " +
                        "JOIN products p ON p.id = sm.product_id " +
                        "JOIN warehouses w ON w.id = sm.warehouse_id " +
                        "WHERE sm.movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') AND sm.movement_at >= :since " + whClause +
                        " GROUP BY sm.product_id, p.sku, p.name, sm.warehouse_id, w.name, DATE(sm.movement_at) " +
                        "ORDER BY sm.product_id, sm.warehouse_id, dt ASC",
                params
        );

        Map<String, List<Double>> seriesMap = new LinkedHashMap<>();
        Map<String, AiDtos.ProductDailyDemandInput> metaMap = new HashMap<>();
        for (Map<String, Object> r : rows) {
            long pid = ((Number) r.get("product_id")).longValue();
            long wid = ((Number) r.get("warehouse_id")).longValue();
            String key = pid + ":" + wid;
            seriesMap.computeIfAbsent(key, k -> new ArrayList<>()).add(((Number) r.get("qty")).doubleValue());
            metaMap.putIfAbsent(key, new AiDtos.ProductDailyDemandInput(
                    pid, String.valueOf(r.get("sku")), String.valueOf(r.get("product_name")),
                    wid, String.valueOf(r.get("warehouse_name")), List.of()
            ));
        }

        List<AiDtos.ProductDailyDemandInput> result = new ArrayList<>();
        for (Map.Entry<String, List<Double>> e : seriesMap.entrySet()) {
            if (e.getValue().size() >= 10) {
                AiDtos.ProductDailyDemandInput meta = metaMap.get(e.getKey());
                result.add(new AiDtos.ProductDailyDemandInput(
                        meta.productId(), meta.sku(), meta.productName(), meta.warehouseId(), meta.warehouseName(), e.getValue()
                ));
            }
        }
        return result;
    }

    private void validateForecastOutput(AiDtos.ForecastResult result, long expectedProductId) {
        if (result.productId() != expectedProductId || result.predictedTotalDemand() < 0) {
            throw new AppException(ErrorCode.AI_SERVICE_UNAVAILABLE, "Invalid forecast payload returned by AI service");
        }
    }

    private void validateReorderOutput(AiDtos.ReorderResult result, List<AiDtos.ReorderCandidateInput> candidates) {
        if (result.recommendations() == null) {
            return;
        }
        Set<Long> allowedProductIds = candidates.stream()
                .map(AiDtos.ReorderCandidateInput::productId)
                .collect(java.util.stream.Collectors.toSet());
        for (AiDtos.ReorderRecommendationItem item : result.recommendations()) {
            if (item.recommendedOrderQuantity() < 0 || !allowedProductIds.contains(item.productId())) {
                throw new AppException(ErrorCode.AI_SERVICE_UNAVAILABLE, "Invalid reorder output from AI service");
            }
        }
    }

    private void validateAnomalyOutput(AiDtos.AnomalyResult result) {
        if (result.anomalies() == null) {
            throw new AppException(ErrorCode.AI_SERVICE_UNAVAILABLE, "Invalid anomaly output from AI service");
        }
    }

    private List<String> extractKeywords(String question) {
        if (!StringUtils.hasText(question)) {
            return List.of();
        }
        Set<String> stopWords = Set.of(
                "hiện", "tại", "sản", "phẩm", "nào", "đang", "còn", "bao", "nhiêu", "trong", "kho",
                "tồn", "thấp", "hết", "hàng", "đơn", "mua", "bán", "chờ", "duyệt", "nhà", "cung", "cấp",
                "nhập", "xuất", "tháng", "tổng", "quan", "của", "các", "những", "với", "cho", "tôi", "biết"
        );
        return Arrays.stream(question.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}_\\-\\s]", " ").split("\\s+"))
                .map(String::trim)
                .filter(tok -> tok.length() >= 3 && !stopWords.contains(tok))
                .distinct()
                .toList();
    }

    private List<Long> resolveWarehouseFilter(Long requestedWarehouseId, UserPrincipal actor) {
        if (requestedWarehouseId != null) {
            warehouseQueryService.getWarehouse(requestedWarehouseId);
            warehouseScopeService.assertCanAccessWarehouse(actor, requestedWarehouseId);
            return List.of(requestedWarehouseId);
        }
        return warehouseScopeService.getRestrictedWarehouseIds(actor);
    }

    private String buildWarehouseClause(String column, List<Long> scopedWh, MapSqlParameterSource params) {
        if (scopedWh == null || scopedWh.isEmpty()) {
            return "";
        }
        params.addValue("whIds", scopedWh);
        return " AND " + column + " IN (:whIds)";
    }

    private void saveRecommendation(
            String type,
            Long productId,
            Long warehouseId,
            Integer horizonDays,
            BigDecimal predictedDemand,
            BigDecimal recommendedQty,
            BigDecimal confidenceScore,
            Object payload,
            String requestedBy
    ) {
        AiRecommendation rec = new AiRecommendation();
        rec.setRecommendationType(type);
        rec.setProductId(productId);
        rec.setWarehouseId(warehouseId);
        rec.setHorizonDays(horizonDays);
        rec.setPredictedDemand(predictedDemand);
        rec.setRecommendedQty(recommendedQty);
        rec.setConfidenceScore(confidenceScore);
        rec.setRequestedBy(requestedBy);
        rec.setCreatedAt(Instant.now());
        try {
            rec.setPayloadJson(objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException ex) {
            rec.setPayloadJson("{}");
        }
        recommendationRepository.save(rec);
    }

    // =========================================================================
    // New Supply Chain Intelligence, What-If, Briefing & OCR Methods
    // =========================================================================

    @Transactional(readOnly = true)
    public AiDtos.ExpiryRiskResult analyzeExpiryRisk(Long warehouseId, Integer horizonDays, UserPrincipal actor) {
        int horizon = (horizonDays != null && horizonDays >= 7) ? Math.min(horizonDays, 365) : 60;
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("horizonDays", horizon)
                .addValue("since", Timestamp.from(Instant.now().minus(30, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("sb.warehouse_id", scopedWh, params);

        List<AiDtos.ExpiringLotInput> lots = jdbc.query(
                "SELECT sb.product_id, p.sku, p.name AS product_name, sb.warehouse_id, w.name AS warehouse_name, " +
                        "COALESCE(sb.lot_number, '') AS lot_number, sb.expiry_date, " +
                        "DATEDIFF(sb.expiry_date, CURDATE()) AS days_left, " +
                        "sb.quantity_on_hand, COALESCE(sb.average_unit_cost, p.purchase_price, 0) AS unit_cost, " +
                        "COALESCE(sm_agg.out_qty, 0) / 30.0 AS avg_daily_demand " +
                        "FROM stock_balances sb " +
                        "JOIN products p ON p.id = sb.product_id " +
                        "JOIN warehouses w ON w.id = sb.warehouse_id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(ABS(quantity_delta)) AS out_qty " +
                        "           FROM stock_movements WHERE movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') " +
                        "           AND movement_at >= :since GROUP BY product_id, warehouse_id) sm_agg " +
                        "  ON sm_agg.product_id = sb.product_id AND sm_agg.warehouse_id = sb.warehouse_id " +
                        "WHERE sb.quantity_on_hand > 0 AND sb.expiry_date IS NOT NULL " +
                        "  AND DATEDIFF(sb.expiry_date, CURDATE()) <= :horizonDays " + whClause +
                        " ORDER BY sb.expiry_date ASC LIMIT 200",
                params,
                (rs, rowNum) -> new AiDtos.ExpiringLotInput(
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getLong("warehouse_id"),
                        rs.getString("warehouse_name"),
                        rs.getString("lot_number"),
                        rs.getDate("expiry_date").toLocalDate().toString(),
                        rs.getInt("days_left"),
                        rs.getDouble("quantity_on_hand"),
                        Math.max(0.0, rs.getDouble("avg_daily_demand")),
                        Math.max(0.0, rs.getDouble("unit_cost"))
                )
        );
        return aiServiceClient.analyzeExpiryRisk(new AiDtos.FastApiExpiryRiskRequest(lots, horizon));
    }

    @Transactional(readOnly = true)
    public AiDtos.RebalancingResult suggestRebalancing(UserPrincipal actor) {
        List<Long> scopedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(30, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("w.id", scopedWh, params);

        List<AiDtos.WarehouseStockNode> nodes = jdbc.query(
                "SELECT p.id AS product_id, p.sku, p.name AS product_name, w.id AS warehouse_id, w.name AS warehouse_name, " +
                        "GREATEST(0, COALESCE(sb_agg.on_hand, 0) - COALESCE(sb_agg.reserved, 0)) AS available_qty, " +
                        "p.min_stock_level, COALESCE(sm_agg.out_qty, 0) / 30.0 AS avg_daily_demand " +
                        "FROM products p CROSS JOIN warehouses w " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(quantity_on_hand) AS on_hand, SUM(quantity_reserved) AS reserved " +
                        "           FROM stock_balances GROUP BY product_id, warehouse_id) sb_agg " +
                        "  ON sb_agg.product_id = p.id AND sb_agg.warehouse_id = w.id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(ABS(quantity_delta)) AS out_qty " +
                        "           FROM stock_movements WHERE movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') " +
                        "           AND movement_at >= :since GROUP BY product_id, warehouse_id) sm_agg " +
                        "  ON sm_agg.product_id = p.id AND sm_agg.warehouse_id = w.id " +
                        "WHERE p.status = 'ACTIVE' AND w.status = 'ACTIVE' " + whClause +
                        " AND (p.min_stock_level > 0 OR COALESCE(sb_agg.on_hand, 0) > 0) LIMIT 400",
                params,
                (rs, rowNum) -> new AiDtos.WarehouseStockNode(
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getLong("warehouse_id"),
                        rs.getString("warehouse_name"),
                        Math.max(0.0, rs.getDouble("available_qty")),
                        Math.max(0.0, rs.getDouble("min_stock_level")),
                        Math.max(0.0, rs.getDouble("avg_daily_demand"))
                )
        );
        return aiServiceClient.suggestRebalancing(new AiDtos.FastApiRebalancingRequest(nodes, 21, 45));
    }

    @Transactional(readOnly = true)
    public AiDtos.SupplierScorecardResult evaluateSuppliers(UserPrincipal actor) {
        List<Long> scopedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("po.warehouse_id", scopedWh, params);

        List<Map<String, Object>> poRows = jdbc.queryForList(
                "SELECT s.id AS supplier_id, s.code AS supplier_code, s.name AS supplier_name, " +
                        "COUNT(DISTINCT po.id) AS total_orders, " +
                        "SUM(CASE WHEN po.status IN ('RECEIVED', 'PARTIALLY_RECEIVED') THEN 1 ELSE 0 END) AS completed_orders, " +
                        "SUM(CASE WHEN po.status = 'RECEIVED' AND (po.expected_date IS NULL OR DATE(gr_agg.first_received) <= po.expected_date) THEN 1 ELSE 0 END) AS on_time_orders, " +
                        "COALESCE(SUM(poi_agg.ordered_qty), 0) AS ordered_qty, " +
                        "COALESCE(SUM(poi_agg.received_qty), 0) AS received_qty " +
                        "FROM suppliers s " +
                        "LEFT JOIN purchase_orders po ON po.supplier_id = s.id AND po.status NOT IN ('CANCELLED', 'REJECTED', 'DRAFT') " + whClause +
                        " LEFT JOIN (SELECT purchase_order_id, SUM(ordered_quantity) AS ordered_qty, SUM(received_quantity) AS received_qty " +
                        "            FROM purchase_order_items GROUP BY purchase_order_id) poi_agg ON poi_agg.purchase_order_id = po.id " +
                        "LEFT JOIN (SELECT purchase_order_id, MIN(confirmed_at) AS first_received " +
                        "           FROM goods_receipts WHERE status = 'CONFIRMED' GROUP BY purchase_order_id) gr_agg ON gr_agg.purchase_order_id = po.id " +
                        "WHERE s.status = 'ACTIVE' " +
                        "GROUP BY s.id, s.code, s.name ORDER BY total_orders DESC LIMIT 50",
                params
        );

        Map<Long, List<Double>> ltBySupplier = loadRawSupplierLeadTimes();
        List<AiDtos.SupplierOrderMetricInput> inputs = new ArrayList<>();
        for (Map<String, Object> r : poRows) {
            long sid = ((Number) r.get("supplier_id")).longValue();
            inputs.add(new AiDtos.SupplierOrderMetricInput(
                    sid,
                    String.valueOf(r.get("supplier_code")),
                    String.valueOf(r.get("supplier_name")),
                    ((Number) r.get("total_orders")).intValue(),
                    ((Number) r.get("completed_orders")).intValue(),
                    ((Number) r.get("on_time_orders")).intValue(),
                    ((Number) r.get("ordered_qty")).doubleValue(),
                    ((Number) r.get("received_qty")).doubleValue(),
                    ltBySupplier.getOrDefault(sid, List.of()),
                    0.0
            ));
        }
        return aiServiceClient.evaluateSuppliers(new AiDtos.FastApiSupplierScorecardRequest(inputs));
    }

    @Transactional(readOnly = true)
    public AiDtos.AbcXyzResult computeAbcXyz(Long warehouseId, UserPrincipal actor) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(90, ChronoUnit.DAYS)));
        String smWh = buildWarehouseClause("sm.warehouse_id", scopedWh, params);
        String sbWh = buildWarehouseClause("sb.warehouse_id", scopedWh, params);

        List<Map<String, Object>> prodRows = jdbc.queryForList(
                "SELECT p.id AS product_id, p.sku, p.name AS product_name, c.name AS category_name, " +
                        "COALESCE(p.purchase_price, 0) AS unit_cost, " +
                        "COALESCE(sm_agg.out_qty, 0) * 4.0 * COALESCE(p.purchase_price, 1) AS annual_val, " +
                        "COALESCE(sb_agg.on_hand, 0) * COALESCE(p.purchase_price, 1) AS stock_val " +
                        "FROM products p LEFT JOIN categories c ON c.id = p.category_id " +
                        "LEFT JOIN (SELECT sm.product_id, SUM(ABS(sm.quantity_delta)) AS out_qty FROM stock_movements sm " +
                        "           WHERE sm.movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') AND sm.movement_at >= :since " + smWh +
                        "           GROUP BY sm.product_id) sm_agg ON sm_agg.product_id = p.id " +
                        "LEFT JOIN (SELECT sb.product_id, SUM(sb.quantity_on_hand) AS on_hand FROM stock_balances sb " +
                        "           WHERE 1=1 " + sbWh + " GROUP BY sb.product_id) sb_agg ON sb_agg.product_id = p.id " +
                        "WHERE p.status = 'ACTIVE' LIMIT 200",
                params
        );

        List<Map<String, Object>> dailyRows = jdbc.queryForList(
                "SELECT sm.product_id, DATE(sm.movement_at) AS dt, SUM(ABS(sm.quantity_delta)) AS qty " +
                        "FROM stock_movements sm " +
                        "WHERE sm.movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') AND sm.movement_at >= :since " + smWh +
                        " GROUP BY sm.product_id, DATE(sm.movement_at)",
                params
        );
        Map<Long, List<Double>> demandsByProd = new HashMap<>();
        for (Map<String, Object> r : dailyRows) {
            long pid = ((Number) r.get("product_id")).longValue();
            demandsByProd.computeIfAbsent(pid, k -> new ArrayList<>()).add(((Number) r.get("qty")).doubleValue());
        }

        List<AiDtos.AbcXyzSkuInput> inputs = new ArrayList<>();
        for (Map<String, Object> r : prodRows) {
            long pid = ((Number) r.get("product_id")).longValue();
            inputs.add(new AiDtos.AbcXyzSkuInput(
                    pid,
                    String.valueOf(r.get("sku")),
                    String.valueOf(r.get("product_name")),
                    r.get("category_name") != null ? String.valueOf(r.get("category_name")) : null,
                    ((Number) r.get("annual_val")).doubleValue(),
                    ((Number) r.get("stock_val")).doubleValue(),
                    demandsByProd.getOrDefault(pid, List.of())
            ));
        }
        return aiServiceClient.computeAbcXyz(new AiDtos.FastApiAbcXyzRequest(inputs));
    }

    @Transactional(readOnly = true)
    public AiDtos.WhatIfResult simulateWhatIf(AiDtos.WhatIfSimulationRequest request, UserPrincipal actor) {
        Long warehouseId = request != null ? request.warehouseId() : null;
        double mult = (request != null && request.demandMultiplier() != null) ? request.demandMultiplier() : 1.3;
        int ltDelta = (request != null && request.leadTimeDeltaDays() != null) ? request.leadTimeDeltaDays() : 5;
        int horizon = (request != null && request.horizonDays() != null) ? request.horizonDays() : 30;

        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        Map<String, Double> incoming = loadIncomingPoQuantities(scopedWh);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(30, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("w.id", scopedWh, params);

        List<AiDtos.WhatIfSkuInput> items = jdbc.query(
                "SELECT p.id AS product_id, p.sku, p.name AS product_name, COALESCE(p.purchase_price, 0) AS unit_cost, " +
                        "w.id AS warehouse_id, w.name AS warehouse_name, " +
                        "GREATEST(0, COALESCE(sb_agg.on_hand, 0) - COALESCE(sb_agg.reserved, 0)) AS available_qty, " +
                        "COALESCE(sm_agg.out_qty, 0) / 30.0 AS avg_daily_demand " +
                        "FROM products p CROSS JOIN warehouses w " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(quantity_on_hand) AS on_hand, SUM(quantity_reserved) AS reserved " +
                        "           FROM stock_balances GROUP BY product_id, warehouse_id) sb_agg " +
                        "  ON sb_agg.product_id = p.id AND sb_agg.warehouse_id = w.id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(ABS(quantity_delta)) AS out_qty " +
                        "           FROM stock_movements WHERE movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') " +
                        "           AND movement_at >= :since GROUP BY product_id, warehouse_id) sm_agg " +
                        "  ON sm_agg.product_id = p.id AND sm_agg.warehouse_id = w.id " +
                        "WHERE p.status = 'ACTIVE' AND w.status = 'ACTIVE' " + whClause +
                        " AND COALESCE(sm_agg.out_qty, 0) > 0 LIMIT 200",
                params,
                (rs, rowNum) -> {
                    long pid = rs.getLong("product_id");
                    long wid = rs.getLong("warehouse_id");
                    return new AiDtos.WhatIfSkuInput(
                            pid,
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            wid,
                            rs.getString("warehouse_name"),
                            Math.max(0.0, rs.getDouble("available_qty")),
                            incoming.getOrDefault(pid + ":" + wid, 0.0),
                            Math.max(0.0, rs.getDouble("avg_daily_demand")),
                            5,
                            Math.max(0.0, rs.getDouble("unit_cost"))
                    );
                }
        );
        return aiServiceClient.simulateWhatIf(new AiDtos.FastApiWhatIfRequest(mult, ltDelta, horizon, items));
    }

    @Transactional(readOnly = true)
    public AiDtos.ShrinkageAuditResult analyzeShrinkage(Long warehouseId, Integer lookbackDays, UserPrincipal actor) {
        int days = (lookbackDays != null && lookbackDays > 0) ? Math.min(lookbackDays, 365) : 90;
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(days, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("sm.warehouse_id", scopedWh, params);

        List<AiDtos.ShrinkageEventInput> events = jdbc.query(
                "SELECT sm.movement_type, sm.warehouse_id, w.name AS warehouse_name, sm.product_id, p.sku, p.name AS product_name, " +
                        "sm.performed_by, sm.quantity_delta, COALESCE(sm.unit_cost, p.purchase_price, 0) AS unit_cost, " +
                        "sm.reason, sm.movement_at " +
                        "FROM stock_movements sm " +
                        "JOIN products p ON p.id = sm.product_id " +
                        "JOIN warehouses w ON w.id = sm.warehouse_id " +
                        "WHERE sm.movement_type = 'ADJUSTMENT_OUT' AND sm.quantity_delta < 0 AND sm.movement_at >= :since " + whClause +
                        " ORDER BY sm.movement_at DESC LIMIT 300",
                params,
                (rs, rowNum) -> new AiDtos.ShrinkageEventInput(
                        "ADJUSTMENT",
                        rs.getLong("warehouse_id"),
                        rs.getString("warehouse_name"),
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getString("performed_by"),
                        rs.getDouble("quantity_delta"),
                        Math.max(0.0, rs.getDouble("unit_cost")),
                        rs.getString("reason"),
                        rs.getTimestamp("movement_at").toInstant().toString()
                )
        );
        return aiServiceClient.analyzeShrinkage(new AiDtos.FastApiShrinkageAuditRequest(events));
    }

    @Transactional(readOnly = true)
    public AiDtos.ExecutiveBriefingResult generateBriefing(UserPrincipal actor) {
        List<Long> scopedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        String alertWh = buildWarehouseClause("warehouse_id", scopedWh, params);
        String sbWh = buildWarehouseClause("sb.warehouse_id", scopedWh, params);
        String poWh = buildWarehouseClause("po.warehouse_id", scopedWh, params);
        String soWh = buildWarehouseClause("so.warehouse_id", scopedWh, params);

        Long openAlerts = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN'" + alertWh, params, Long.class);
        Long criticalAlerts = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN' AND severity IN ('CRITICAL','HIGH')" + alertWh, params, Long.class);
        Long lowStock = jdbc.queryForObject(
                "SELECT COUNT(*) FROM ai_inventory_alerts WHERE status = 'OPEN' AND alert_type IN ('LOW_STOCK','OUT_OF_STOCK')" + alertWh, params, Long.class);
        Long expiringLots = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_balances sb WHERE sb.quantity_on_hand > 0 AND sb.expiry_date IS NOT NULL AND DATEDIFF(sb.expiry_date, CURDATE()) <= 60" + sbWh, params, Long.class);
        Long pendingPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders po WHERE po.status = 'PENDING'" + poWh, params, Long.class);
        Long openSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders so WHERE so.status IN ('PENDING','APPROVED','PROCESSING')" + soWh, params, Long.class);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("open_alerts", openAlerts != null ? openAlerts : 0L);
        metrics.put("critical_alerts", criticalAlerts != null ? criticalAlerts : 0L);
        metrics.put("low_stock_count", lowStock != null ? lowStock : 0L);
        metrics.put("expiring_lots_count", expiringLots != null ? expiringLots : 0L);
        metrics.put("pending_pos", pendingPos != null ? pendingPos : 0L);
        metrics.put("open_sos", openSos != null ? openSos : 0L);

        String scopeLabel = scopedWh.isEmpty() ? "Toàn hệ thống" : ("Phạm vi " + scopedWh.size() + " kho được phân công");
        List<String> roles = actor.getRoleCodes() != null ? new ArrayList<>(actor.getRoleCodes()) : List.of();
        return aiServiceClient.generateBriefing(new AiDtos.FastApiExecutiveBriefingRequest(
                actor.getUsername(), roles, scopeLabel, metrics
        ));
    }

    @Transactional(readOnly = true)
    public AiDtos.ReceiptOcrResult parseReceiptDocument(AiDtos.ReceiptOcrVerifyRequest request, UserPrincipal actor) {
        List<AiDtos.ExpectedPoLineInput> expectedLines = new ArrayList<>();
        if (request != null && StringUtils.hasText(request.poNumber())) {
            List<Long> scopedWh = warehouseScopeService.getRestrictedWarehouseIds(actor);
            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("poNumber", request.poNumber().trim());
            String whClause = buildWarehouseClause("po.warehouse_id", scopedWh, params);
            expectedLines = jdbc.query(
                    "SELECT poi.product_id, p.sku, p.name AS product_name, " +
                            "GREATEST(0, poi.ordered_quantity - poi.received_quantity) AS remaining_qty " +
                            "FROM purchase_order_items poi " +
                            "JOIN purchase_orders po ON po.id = poi.purchase_order_id " +
                            "JOIN products p ON p.id = poi.product_id " +
                            "WHERE po.po_number = :poNumber " + whClause,
                    params,
                    (rs, rowNum) -> new AiDtos.ExpectedPoLineInput(
                            rs.getLong("product_id"),
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            rs.getDouble("remaining_qty")
                    )
            );
        }
        return aiServiceClient.parseReceiptDocument(new AiDtos.FastApiReceiptOcrRequest(
                request != null ? request.imageBase64() : null,
                (request != null && StringUtils.hasText(request.mimeType())) ? request.mimeType() : "image/jpeg",
                request != null ? request.rawText() : null,
                request != null ? request.poNumber() : null,
                expectedLines
        ));
    }

    private Map<Long, List<Double>> loadRawSupplierLeadTimes() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT po.supplier_id, DATEDIFF(DATE(gr.confirmed_at), po.order_date) AS lt_days " +
                        "FROM goods_receipts gr " +
                        "JOIN purchase_orders po ON po.id = gr.purchase_order_id " +
                        "WHERE gr.status = 'CONFIRMED' AND gr.confirmed_at IS NOT NULL",
                new MapSqlParameterSource()
        );
        Map<Long, List<Double>> map = new HashMap<>();
        for (Map<String, Object> r : rows) {
            if (r.get("lt_days") == null) continue;
            long sid = ((Number) r.get("supplier_id")).longValue();
            double d = Math.max(1.0, ((Number) r.get("lt_days")).doubleValue());
            map.computeIfAbsent(sid, k -> new ArrayList<>()).add(d);
        }
        return map;
    }

    private Map<Long, SupplierLeadTimeStats> loadSupplierLeadTimeStats() {
        Map<Long, List<Double>> raw = loadRawSupplierLeadTimes();
        Map<Long, SupplierLeadTimeStats> out = new HashMap<>();
        for (Map.Entry<Long, List<Double>> e : raw.entrySet()) {
            List<Double> vals = e.getValue();
            if (vals.isEmpty()) continue;
            double avg = vals.stream().mapToDouble(Double::doubleValue).average().orElse(5.0);
            double var = vals.stream().mapToDouble(v -> (v - avg) * (v - avg)).average().orElse(0.0);
            out.put(e.getKey(), new SupplierLeadTimeStats(avg, Math.sqrt(var)));
        }
        return out;
    }

    private record SupplierInfo(Long supplierId, String supplierName) {}
    private record SupplierLeadTimeStats(double avgDays, double stdDev) {}
}
