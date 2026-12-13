package com.iscms.backend.integration.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.integration.ai.AiServiceClient;
import com.iscms.backend.integration.ai.dto.AiDtos;
import com.iscms.backend.integration.ai.entity.AiRecommendation;
import com.iscms.backend.integration.ai.repository.AiRecommendationRepository;
import com.iscms.backend.masterdata.common.MasterDataQueryService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.service.WarehouseQueryService;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AiAnalyticsService {

    private static final Set<Integer> ALLOWED_HORIZONS = Set.of(7, 14, 30);

    private final AiServiceClient aiServiceClient;
    private final AiRecommendationRepository recommendationRepository;
    private final NamedParameterJdbcTemplate jdbc;
    private final MasterDataQueryService masterDataQueryService;
    private final WarehouseQueryService warehouseQueryService;
    private final WarehouseScopeService warehouseScopeService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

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

        AiDtos.ForecastResult result = aiServiceClient.forecast(new AiDtos.FastApiForecastRequest(
                product.id(),
                product.sku(),
                request.warehouseId(),
                horizon,
                history
        ));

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
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);

        Map<Long, SupplierInfo> latestSuppliers = loadLatestSupplierByProduct();

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(lookbackDays, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("w.id", scopedWh, params);

        List<AiDtos.ReorderCandidateInput> candidates = jdbc.query(
                "SELECT p.id AS product_id, p.sku, p.name AS product_name, w.id AS warehouse_id, " +
                        "COALESCE(sb_agg.available_qty, 0) AS available_qty, p.min_stock_level, " +
                        "COALESCE(sm_agg.outbound_qty, 0) AS outbound_qty " +
                        "FROM products p " +
                        "CROSS JOIN warehouses w " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(quantity_on_hand - quantity_reserved) AS available_qty " +
                        "           FROM stock_balances GROUP BY product_id, warehouse_id) sb_agg " +
                        "  ON sb_agg.product_id = p.id AND sb_agg.warehouse_id = w.id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, SUM(ABS(quantity_delta)) AS outbound_qty " +
                        "           FROM stock_movements " +
                        "           WHERE movement_type IN ('OUTBOUND_ISSUE', 'TRANSFER_OUT') AND movement_at >= :since " +
                        "           GROUP BY product_id, warehouse_id) sm_agg " +
                        "  ON sm_agg.product_id = p.id AND sm_agg.warehouse_id = w.id " +
                        "WHERE p.status = 'ACTIVE' AND w.status = 'ACTIVE' " + whClause +
                        " AND (p.min_stock_level > 0 OR COALESCE(sb_agg.available_qty, 0) > 0 OR COALESCE(sm_agg.outbound_qty, 0) > 0) " +
                        "ORDER BY COALESCE(sb_agg.available_qty, 0) ASC, p.id ASC LIMIT 200",
                params,
                (rs, rowNum) -> {
                    long productId = rs.getLong("product_id");
                    SupplierInfo supplier = latestSuppliers.get(productId);
                    double avgDailyDemand = rs.getDouble("outbound_qty") / lookbackDays;
                    return new AiDtos.ReorderCandidateInput(
                            productId,
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            rs.getLong("warehouse_id"),
                            Math.max(0.0, rs.getDouble("available_qty")),
                            rs.getDouble("min_stock_level"),
                            5,
                            avgDailyDemand,
                            supplier != null ? supplier.supplierId() : null,
                            supplier != null ? supplier.supplierName() : null
                    );
                }
        );

        AiDtos.ReorderResult result = aiServiceClient.reorderRecommendations(new AiDtos.FastApiReorderRequest(candidates));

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
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);

        MapSqlParameterSource moveParams = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(lookbackDays, ChronoUnit.DAYS)));
        String moveWhClause = buildWarehouseClause("sm.warehouse_id", scopedWh, moveParams);

        List<AiDtos.MovementInput> movements = jdbc.query(
                "SELECT sm.id, sm.product_id, p.sku, sm.warehouse_id, sm.movement_type, " +
                        "ABS(sm.quantity_delta) AS qty, sm.movement_at " +
                        "FROM stock_movements sm " +
                        "JOIN products p ON p.id = sm.product_id " +
                        "WHERE sm.movement_at >= :since " + moveWhClause +
                        " ORDER BY sm.movement_at DESC LIMIT 500",
                moveParams,
                (rs, rowNum) -> new AiDtos.MovementInput(
                        rs.getLong("id"),
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getLong("warehouse_id"),
                        rs.getString("movement_type"),
                        rs.getDouble("qty"),
                        rs.getTimestamp("movement_at").toInstant().toString()
                )
        );

        MapSqlParameterSource slowParams = new MapSqlParameterSource()
                .addValue("slowMovingDays", slowMovingDays);
        String slowWhClause = buildWarehouseClause("sb.warehouse_id", scopedWh, slowParams);

        List<AiDtos.SlowMovingInput> slowMoving = jdbc.query(
                "SELECT sb.product_id, p.sku, p.name AS product_name, sb.warehouse_id, " +
                        "SUM(sb.quantity_on_hand) AS on_hand, " +
                        "COALESCE(TIMESTAMPDIFF(DAY, MAX(out_sm.last_out), UTC_TIMESTAMP(6)), " +
                        "         TIMESTAMPDIFF(DAY, MIN(sb.created_at), UTC_TIMESTAMP(6))) AS days_idle " +
                        "FROM stock_balances sb " +
                        "JOIN products p ON p.id = sb.product_id " +
                        "LEFT JOIN (SELECT product_id, warehouse_id, MAX(movement_at) AS last_out " +
                        "           FROM stock_movements WHERE movement_type = 'OUTBOUND_ISSUE' " +
                        "           GROUP BY product_id, warehouse_id) out_sm " +
                        "  ON out_sm.product_id = sb.product_id AND out_sm.warehouse_id = sb.warehouse_id " +
                        "WHERE p.status = 'ACTIVE' " + slowWhClause +
                        " GROUP BY sb.product_id, p.sku, p.name, sb.warehouse_id " +
                        "HAVING SUM(sb.quantity_on_hand) > 0 AND days_idle >= :slowMovingDays " +
                        "ORDER BY days_idle DESC LIMIT 100",
                slowParams,
                (rs, rowNum) -> new AiDtos.SlowMovingInput(
                        rs.getLong("product_id"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getLong("warehouse_id"),
                        rs.getDouble("on_hand"),
                        Math.max(0, rs.getInt("days_idle"))
                )
        );

        AiDtos.AnomalyResult result = aiServiceClient.detectAnomalies(new AiDtos.FastApiAnomalyRequest(movements, slowMoving));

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
    public AiDtos.AssistantResult askAssistant(AiDtos.AssistantQueryRequest request, UserPrincipal actor) {
        List<Long> scopedWh = resolveWarehouseFilter(request.warehouseId(), actor);
        Set<String> perms = actor.getPermissionCodes();

        List<String> allowedScopes = new ArrayList<>();
        List<String> deniedScopes = new ArrayList<>();

        Map<String, Object> inventorySummary = Map.of();
        if (perms.contains("INVENTORY_READ")) {
            allowedScopes.add("INVENTORY");
            inventorySummary = buildInventorySummary(scopedWh);
        } else {
            deniedScopes.add("INVENTORY");
        }

        Map<String, Object> purchaseSummary = Map.of();
        if (perms.contains("PURCHASE_READ")) {
            allowedScopes.add("PURCHASE");
            purchaseSummary = buildPurchaseSummary(scopedWh);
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

        AiDtos.AssistantResult result = aiServiceClient.askAssistant(new AiDtos.FastApiAssistantRequest(
                request.question(),
                allowedScopes,
                deniedScopes,
                inventorySummary,
                purchaseSummary,
                salesSummary,
                reportSummary
        ));

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.AI_ASSISTANT_QUERY,
                actor.getId(),
                actor.getUsername(),
                "AI_ASSISTANT",
                request.warehouseId() != null ? String.valueOf(request.warehouseId()) : "GLOBAL",
                "AI assistant query answered using scopes=" + allowedScopes + ", denied=" + deniedScopes
        ));
        return result;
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
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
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

    private Map<String, Object> buildInventorySummary(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String sbWhClause = buildWarehouseClause("sb.warehouse_id", scopedWh, params);
        String whJoinFilter = scopedWh.isEmpty() ? "" : "AND sb.warehouse_id IN (:whIds)";

        BigDecimal totalOnHand = jdbc.queryForObject(
                "SELECT COALESCE(SUM(sb.quantity_on_hand), 0) FROM stock_balances sb WHERE 1=1" + sbWhClause,
                params, BigDecimal.class);
        Long lowStockCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT p.id, COALESCE(SUM(sb.quantity_on_hand), 0) AS qty, p.min_stock_level
                    FROM products p
                    LEFT JOIN stock_balances sb ON sb.product_id = p.id %s
                    WHERE p.status = 'ACTIVE' AND p.min_stock_level > 0
                    GROUP BY p.id, p.min_stock_level
                    HAVING qty > 0 AND qty <= p.min_stock_level
                ) t
                """.formatted(whJoinFilter), params, Long.class);
        Long outOfStockCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT p.id, COALESCE(SUM(sb.quantity_on_hand), 0) AS qty
                    FROM products p
                    LEFT JOIN stock_balances sb ON sb.product_id = p.id %s
                    WHERE p.status = 'ACTIVE'
                    GROUP BY p.id
                    HAVING qty <= 0
                ) t
                """.formatted(whJoinFilter), params, Long.class);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_on_hand", totalOnHand != null ? totalOnHand : BigDecimal.ZERO);
        summary.put("low_stock_count", lowStockCount != null ? lowStockCount : 0L);
        summary.put("out_of_stock_count", outOfStockCount != null ? outOfStockCount : 0L);
        return summary;
    }

    private Map<String, Object> buildPurchaseSummary(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("warehouse_id", scopedWh, params);

        Long totalPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders WHERE 1=1" + whClause, params, Long.class);
        Long pendingPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders WHERE status = 'PENDING'" + whClause, params, Long.class);
        Long approvedPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders WHERE status IN ('APPROVED', 'PARTIALLY_RECEIVED')" + whClause,
                params, Long.class);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_pos", totalPos != null ? totalPos : 0L);
        summary.put("pending_pos", pendingPos != null ? pendingPos : 0L);
        summary.put("approved_pos", approvedPos != null ? approvedPos : 0L);
        return summary;
    }

    private Map<String, Object> buildSalesSummary(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("warehouse_id", scopedWh, params);

        Long totalSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders WHERE 1=1" + whClause, params, Long.class);
        Long pendingSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders WHERE status = 'PENDING'" + whClause, params, Long.class);
        Long approvedSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders WHERE status IN ('APPROVED', 'PROCESSING')" + whClause,
                params, Long.class);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_sos", totalSos != null ? totalSos : 0L);
        summary.put("pending_sos", pendingSos != null ? pendingSos : 0L);
        summary.put("approved_sos", approvedSos != null ? approvedSos : 0L);
        return summary;
    }

    private Map<String, Object> buildReportSummary(List<Long> scopedWh) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("since", Timestamp.from(Instant.now().minus(30, ChronoUnit.DAYS)));
        String whClause = buildWarehouseClause("warehouse_id", scopedWh, params);

        Long movementCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_movements WHERE movement_at >= :since" + whClause,
                params, Long.class);
        BigDecimal inbound30d = jdbc.queryForObject(
                "SELECT COALESCE(SUM(quantity_delta), 0) FROM stock_movements " +
                        "WHERE quantity_delta > 0 AND movement_at >= :since" + whClause,
                params, BigDecimal.class);
        BigDecimal outbound30d = jdbc.queryForObject(
                "SELECT COALESCE(SUM(ABS(quantity_delta)), 0) FROM stock_movements " +
                        "WHERE quantity_delta < 0 AND movement_at >= :since" + whClause,
                params, BigDecimal.class);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("movements_30d", movementCount != null ? movementCount : 0L);
        summary.put("inbound_qty_30d", inbound30d != null ? inbound30d : BigDecimal.ZERO);
        summary.put("outbound_qty_30d", outbound30d != null ? outbound30d : BigDecimal.ZERO);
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

    private record SupplierInfo(Long supplierId, String supplierName) {}
}
