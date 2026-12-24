package com.iscms.backend.reporting.service;

import com.iscms.backend.reporting.dto.DashboardSummaryResponse;
import com.iscms.backend.reporting.dto.InboundOutboundChartPoint;
import com.iscms.backend.reporting.dto.ProductPerformanceItem;
import com.iscms.backend.reporting.dto.ReportRows;
import com.iscms.backend.reporting.dto.SupplierPerformanceItem;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportingService {

    private final NamedParameterJdbcTemplate jdbc;
    private final WarehouseScopeService warehouseScopeService;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary(
            Long warehouseId,
            LocalDate fromDate,
            LocalDate toDate,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whClause = buildWarehouseClause("warehouse_id", scopedWh, params);
        String sbWhClause = buildWarehouseClause("sb.warehouse_id", scopedWh, params);

        Long totalProducts = jdbc.queryForObject(
                "SELECT COUNT(*) FROM products WHERE status = 'ACTIVE'", new MapSqlParameterSource(), Long.class);
        Long totalWarehouses = jdbc.queryForObject(
                "SELECT COUNT(*) FROM warehouses WHERE status = 'ACTIVE'" + buildWarehouseClause("id", scopedWh, params),
                params, Long.class);
        BigDecimal totalValue = jdbc.queryForObject(
                "SELECT COALESCE(SUM(sb.quantity_on_hand * sb.average_unit_cost), 0) FROM stock_balances sb WHERE 1=1" + sbWhClause,
                params, BigDecimal.class);
        Long totalPos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchase_orders WHERE 1=1" + whClause, params, Long.class);
        Long totalSos = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sales_orders WHERE 1=1" + whClause, params, Long.class);

        Long lowStock = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT p.id, COALESCE(SUM(sb.quantity_on_hand), 0) AS qty, p.min_stock_level
                    FROM products p
                    LEFT JOIN stock_balances sb ON sb.product_id = p.id %s
                    WHERE p.status = 'ACTIVE' AND p.min_stock_level > 0
                    GROUP BY p.id, p.min_stock_level
                    HAVING qty > 0 AND qty <= p.min_stock_level
                ) t
                """.formatted(scopedWh.isEmpty() ? "" : "AND sb.warehouse_id IN (:whIds)"), params, Long.class);

        Long outOfStock = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT p.id, COALESCE(SUM(sb.quantity_on_hand), 0) AS qty
                    FROM products p
                    LEFT JOIN stock_balances sb ON sb.product_id = p.id %s
                    WHERE p.status = 'ACTIVE'
                    GROUP BY p.id
                    HAVING qty <= 0
                ) t
                """.formatted(scopedWh.isEmpty() ? "" : "AND sb.warehouse_id IN (:whIds)"), params, Long.class);

        String dateClause = buildDateClause("movement_at", fromDate, toDate, params);
        BigDecimal totalIn = jdbc.queryForObject(
                "SELECT COALESCE(SUM(quantity_delta), 0) FROM stock_movements WHERE quantity_delta > 0" + whClause + dateClause,
                params, BigDecimal.class);
        BigDecimal totalOut = jdbc.queryForObject(
                "SELECT COALESCE(SUM(ABS(quantity_delta)), 0) FROM stock_movements WHERE quantity_delta < 0" + whClause + dateClause,
                params, BigDecimal.class);

        List<DashboardSummaryResponse.RecentActivityItem> recent = jdbc.query("""
                SELECT 'MOVEMENT' AS src, m.movement_code AS code,
                       CONCAT(m.movement_type, ' ', m.quantity_delta, ' (', m.reference_code, ')') AS descr,
                       m.performed_by AS actor, m.movement_at AS occurred_at
                FROM stock_movements m
                WHERE 1=1 %s
                ORDER BY m.movement_at DESC
                LIMIT 10
                """.formatted(buildWarehouseClause("m.warehouse_id", scopedWh, params)),
                params,
                (rs, rowNum) -> new DashboardSummaryResponse.RecentActivityItem(
                        rs.getString("src"),
                        rs.getString("code"),
                        rs.getString("descr"),
                        rs.getString("actor"),
                        rs.getTimestamp("occurred_at").toInstant()
                ));

        return new DashboardSummaryResponse(
                totalProducts != null ? totalProducts : 0L,
                totalWarehouses != null ? totalWarehouses : 0L,
                totalValue != null ? totalValue : BigDecimal.ZERO,
                totalPos != null ? totalPos : 0L,
                totalSos != null ? totalSos : 0L,
                lowStock != null ? lowStock : 0L,
                outOfStock != null ? outOfStock : 0L,
                totalIn != null ? totalIn : BigDecimal.ZERO,
                totalOut != null ? totalOut : BigDecimal.ZERO,
                recent
        );
    }

    @Transactional(readOnly = true)
    public List<InboundOutboundChartPoint> getInboundOutboundChart(
            Long warehouseId,
            LocalDate fromDate,
            LocalDate toDate,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        String sql = """
                SELECT DATE(movement_at) AS mv_date,
                       COALESCE(SUM(CASE WHEN quantity_delta > 0 THEN quantity_delta ELSE 0 END), 0) AS in_qty,
                       COALESCE(SUM(CASE WHEN quantity_delta < 0 THEN ABS(quantity_delta) ELSE 0 END), 0) AS out_qty
                FROM stock_movements
                WHERE 1=1 %s %s
                GROUP BY DATE(movement_at)
                ORDER BY mv_date ASC
                """.formatted(
                buildWarehouseClause("warehouse_id", scopedWh, params),
                buildDateClause("movement_at", fromDate, toDate, params)
        );
        return jdbc.query(sql, params, (rs, rowNum) -> new InboundOutboundChartPoint(
                rs.getDate("mv_date").toLocalDate(),
                rs.getBigDecimal("in_qty"),
                rs.getBigDecimal("out_qty")
        ));
    }

    @Transactional(readOnly = true)
    public List<ProductPerformanceItem> getTopSellingProducts(
            Long warehouseId,
            LocalDate fromDate,
            LocalDate toDate,
            int limit,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("limit", Math.max(1, Math.min(limit, 50)));
        String sql = """
                SELECT p.id AS product_id, p.sku, p.name AS product_name,
                       COALESCE(SUM(ABS(m.quantity_delta)), 0) AS qty,
                       COALESCE(SUM(ABS(m.quantity_delta) * p.selling_price), 0) AS amt
                FROM stock_movements m
                JOIN products p ON p.id = m.product_id
                WHERE m.movement_type = 'OUTBOUND_ISSUE' %s %s
                GROUP BY p.id, p.sku, p.name
                ORDER BY qty DESC
                LIMIT :limit
                """.formatted(
                buildWarehouseClause("m.warehouse_id", scopedWh, params),
                buildDateClause("m.movement_at", fromDate, toDate, params)
        );
        return jdbc.query(sql, params, (rs, rowNum) -> new ProductPerformanceItem(
                rs.getLong("product_id"),
                rs.getString("sku"),
                rs.getString("product_name"),
                rs.getBigDecimal("qty"),
                rs.getBigDecimal("amt")
        ));
    }

    @Transactional(readOnly = true)
    public List<ProductPerformanceItem> getSlowMovingProducts(
            Long warehouseId,
            int daysWithoutOutbound,
            int limit,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        Instant cutoff = LocalDate.now().minusDays(Math.max(daysWithoutOutbound, 1)).atStartOfDay(ZoneOffset.UTC).toInstant();
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("cutoff", Timestamp.from(cutoff))
                .addValue("limit", Math.max(1, Math.min(limit, 50)));

        String sql = """
                SELECT p.id AS product_id, p.sku, p.name AS product_name,
                       COALESCE(SUM(sb.quantity_on_hand), 0) AS qty,
                       COALESCE(SUM(sb.quantity_on_hand * sb.average_unit_cost), 0) AS amt
                FROM stock_balances sb
                JOIN products p ON p.id = sb.product_id
                WHERE sb.quantity_on_hand > 0 %s
                  AND NOT EXISTS (
                      SELECT 1 FROM stock_movements m
                      WHERE m.product_id = sb.product_id
                        AND m.warehouse_id = sb.warehouse_id
                        AND m.quantity_delta < 0
                        AND m.movement_at >= :cutoff
                  )
                GROUP BY p.id, p.sku, p.name
                ORDER BY amt DESC
                LIMIT :limit
                """.formatted(buildWarehouseClause("sb.warehouse_id", scopedWh, params));

        return jdbc.query(sql, params, (rs, rowNum) -> new ProductPerformanceItem(
                rs.getLong("product_id"),
                rs.getString("sku"),
                rs.getString("product_name"),
                rs.getBigDecimal("qty"),
                rs.getBigDecimal("amt")
        ));
    }

    @Transactional(readOnly = true)
    public List<ReportRows.InventoryReportRow> getInventoryReport(
            Long warehouseId,
            Long categoryId,
            Long productId,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        where.append(buildWarehouseClause("sb.warehouse_id", scopedWh, params));
        if (categoryId != null) {
            where.append(" AND p.category_id = :categoryId");
            params.addValue("categoryId", categoryId);
        }
        if (productId != null) {
            where.append(" AND p.id = :productId");
            params.addValue("productId", productId);
        }

        String sql = """
                SELECT p.id AS product_id, p.sku, p.name AS product_name, c.name AS category_name,
                       w.id AS warehouse_id, w.name AS warehouse_name,
                       SUM(sb.quantity_on_hand) AS on_hand,
                       SUM(sb.quantity_reserved) AS reserved,
                       SUM(sb.quantity_on_hand - sb.quantity_reserved) AS available,
                       SUM(sb.quantity_in_transit) AS in_transit,
                       COALESCE(AVG(sb.average_unit_cost), 0) AS avg_cost,
                       SUM(sb.quantity_on_hand * sb.average_unit_cost) AS total_val,
                       p.min_stock_level
                FROM stock_balances sb
                JOIN products p ON p.id = sb.product_id
                JOIN categories c ON c.id = p.category_id
                JOIN warehouses w ON w.id = sb.warehouse_id
                """ + where + """
                 GROUP BY p.id, p.sku, p.name, c.name, w.id, w.name, p.min_stock_level
                ORDER BY w.name ASC, p.sku ASC
                """;

        return jdbc.query(sql, params, (rs, rowNum) -> new ReportRows.InventoryReportRow(
                rs.getLong("product_id"),
                rs.getString("sku"),
                rs.getString("product_name"),
                rs.getString("category_name"),
                rs.getLong("warehouse_id"),
                rs.getString("warehouse_name"),
                rs.getBigDecimal("on_hand"),
                rs.getBigDecimal("reserved"),
                rs.getBigDecimal("available"),
                rs.getBigDecimal("in_transit"),
                rs.getBigDecimal("avg_cost"),
                rs.getBigDecimal("total_val"),
                rs.getBigDecimal("min_stock_level")
        ));
    }

    @Transactional(readOnly = true)
    public List<ReportRows.MovementReportRow> getMovementReport(
            Long warehouseId,
            Long productId,
            String movementType,
            LocalDate fromDate,
            LocalDate toDate,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        where.append(buildWarehouseClause("m.warehouse_id", scopedWh, params));
        where.append(buildDateClause("m.movement_at", fromDate, toDate, params));
        if (productId != null) {
            where.append(" AND m.product_id = :productId");
            params.addValue("productId", productId);
        }
        if (StringUtils.hasText(movementType)) {
            where.append(" AND m.movement_type = :movementType");
            params.addValue("movementType", movementType.trim().toUpperCase());
        }

        String sql = """
                SELECT m.movement_code, m.movement_type, m.reference_code,
                       p.sku, p.name AS product_name, w.name AS warehouse_name,
                       m.quantity_delta, m.unit_cost, m.performed_by, m.movement_at
                FROM stock_movements m
                JOIN products p ON p.id = m.product_id
                JOIN warehouses w ON w.id = m.warehouse_id
                """ + where + " ORDER BY m.movement_at DESC";

        return jdbc.query(sql, params, (rs, rowNum) -> new ReportRows.MovementReportRow(
                rs.getString("movement_code"),
                rs.getString("movement_type"),
                rs.getString("reference_code"),
                rs.getString("sku"),
                rs.getString("product_name"),
                rs.getString("warehouse_name"),
                rs.getBigDecimal("quantity_delta"),
                rs.getBigDecimal("unit_cost"),
                rs.getString("performed_by"),
                rs.getTimestamp("movement_at").toInstant()
        ));
    }

    @Transactional(readOnly = true)
    public List<ReportRows.PurchaseReportRow> getPurchaseReport(
            Long warehouseId,
            Long supplierId,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        where.append(buildWarehouseClause("po.warehouse_id", scopedWh, params));
        if (supplierId != null) {
            where.append(" AND po.supplier_id = :supplierId");
            params.addValue("supplierId", supplierId);
        }
        if (StringUtils.hasText(status)) {
            where.append(" AND po.status = :status");
            params.addValue("status", status.trim().toUpperCase());
        }
        if (fromDate != null) {
            where.append(" AND po.order_date >= :fromOrderDate");
            params.addValue("fromOrderDate", fromDate);
        }
        if (toDate != null) {
            where.append(" AND po.order_date <= :toOrderDate");
            params.addValue("toOrderDate", toDate);
        }

        String sql = """
                SELECT po.id, po.po_number, s.name AS supplier_name, w.name AS warehouse_name,
                       po.order_date, po.status, po.total_amount
                FROM purchase_orders po
                JOIN suppliers s ON s.id = po.supplier_id
                JOIN warehouses w ON w.id = po.warehouse_id
                """ + where + " ORDER BY po.order_date DESC, po.id DESC";

        return jdbc.query(sql, params, (rs, rowNum) -> new ReportRows.PurchaseReportRow(
                rs.getLong("id"),
                rs.getString("po_number"),
                rs.getString("supplier_name"),
                rs.getString("warehouse_name"),
                rs.getDate("order_date").toLocalDate(),
                rs.getString("status"),
                rs.getBigDecimal("total_amount")
        ));
    }

    @Transactional(readOnly = true)
    public List<ReportRows.SalesReportRow> getSalesReport(
            Long warehouseId,
            Long customerId,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            UserPrincipal actor
    ) {
        List<Long> scopedWh = resolveWarehouseFilter(warehouseId, actor);
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        where.append(buildWarehouseClause("so.warehouse_id", scopedWh, params));
        if (customerId != null) {
            where.append(" AND so.customer_id = :customerId");
            params.addValue("customerId", customerId);
        }
        if (StringUtils.hasText(status)) {
            where.append(" AND so.status = :status");
            params.addValue("status", status.trim().toUpperCase());
        }
        if (fromDate != null) {
            where.append(" AND so.order_date >= :fromOrderDate");
            params.addValue("fromOrderDate", fromDate);
        }
        if (toDate != null) {
            where.append(" AND so.order_date <= :toOrderDate");
            params.addValue("toOrderDate", toDate);
        }

        String sql = """
                SELECT so.id, so.so_number, c.name AS customer_name, w.name AS warehouse_name,
                       so.order_date, so.status, so.total_amount
                FROM sales_orders so
                JOIN customers c ON c.id = so.customer_id
                JOIN warehouses w ON w.id = so.warehouse_id
                """ + where + " ORDER BY so.order_date DESC, so.id DESC";

        return jdbc.query(sql, params, (rs, rowNum) -> new ReportRows.SalesReportRow(
                rs.getLong("id"),
                rs.getString("so_number"),
                rs.getString("customer_name"),
                rs.getString("warehouse_name"),
                rs.getDate("order_date").toLocalDate(),
                rs.getString("status"),
                rs.getBigDecimal("total_amount")
        ));
    }

    @Transactional(readOnly = true)
    public List<SupplierPerformanceItem> getSupplierPerformance(LocalDate fromDate, LocalDate toDate) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder dateFilter = new StringBuilder();
        if (fromDate != null) {
            dateFilter.append(" AND po.order_date >= :fromOrderDate");
            params.addValue("fromOrderDate", fromDate);
        }
        if (toDate != null) {
            dateFilter.append(" AND po.order_date <= :toOrderDate");
            params.addValue("toOrderDate", toDate);
        }

        String sql = """
                SELECT s.id AS supplier_id, s.code AS supplier_code, s.name AS supplier_name,
                       COUNT(po.id) AS total_orders,
                       SUM(CASE WHEN po.status = 'RECEIVED' THEN 1 ELSE 0 END) AS received_orders,
                       COALESCE(SUM(CASE WHEN po.status <> 'CANCELLED' AND po.status <> 'REJECTED' THEN po.total_amount ELSE 0 END), 0) AS total_spend
                FROM suppliers s
                LEFT JOIN purchase_orders po ON po.supplier_id = s.id %s
                GROUP BY s.id, s.code, s.name
                ORDER BY total_spend DESC
                """.formatted(dateFilter);

        return jdbc.query(sql, params, (rs, rowNum) -> new SupplierPerformanceItem(
                rs.getLong("supplier_id"),
                rs.getString("supplier_code"),
                rs.getString("supplier_name"),
                rs.getLong("total_orders"),
                rs.getLong("received_orders"),
                rs.getBigDecimal("total_spend")
        ));
    }

    @Transactional(readOnly = true)
    public byte[] exportReportCsv(String type, Long warehouseId, LocalDate fromDate, LocalDate toDate, UserPrincipal actor) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        String normalized = type.trim().toUpperCase();
        switch (normalized) {
            case "INVENTORY" -> {
                sb.append("SKU,Product,Category,Warehouse,OnHand,Reserved,Available,InTransit,AvgCost,TotalValue\n");
                for (var r : getInventoryReport(warehouseId, null, null, actor)) {
                    sb.append(csv(r.sku())).append(',').append(csv(r.productName())).append(',')
                            .append(csv(r.categoryName())).append(',').append(csv(r.warehouseName())).append(',')
                            .append(csvNum(r.quantityOnHand(), 3)).append(',').append(csvNum(r.quantityReserved(), 3)).append(',')
                            .append(csvNum(r.quantityAvailable(), 3)).append(',').append(csvNum(r.quantityInTransit(), 3)).append(',')
                            .append(csvNum(r.averageUnitCost(), 2)).append(',').append(csvNum(r.totalValue(), 0)).append('\n');
                }
            }
            case "PURCHASES" -> {
                sb.append("PONumber,Supplier,Warehouse,OrderDate,Status,TotalAmount\n");
                for (var r : getPurchaseReport(warehouseId, null, null, fromDate, toDate, actor)) {
                    sb.append(csv(r.poNumber())).append(',').append(csv(r.supplierName())).append(',')
                            .append(csv(r.warehouseName())).append(',').append(r.orderDate()).append(',')
                            .append(r.status()).append(',').append(csvNum(r.totalAmount(), 0)).append('\n');
                }
            }
            case "SALES" -> {
                sb.append("SONumber,Customer,Warehouse,OrderDate,Status,TotalAmount\n");
                for (var r : getSalesReport(warehouseId, null, null, fromDate, toDate, actor)) {
                    sb.append(csv(r.soNumber())).append(',').append(csv(r.customerName())).append(',')
                            .append(csv(r.warehouseName())).append(',').append(r.orderDate()).append(',')
                            .append(r.status()).append(',').append(csvNum(r.totalAmount(), 0)).append('\n');
                }
            }
            default -> {
                sb.append("MovementCode,Type,Reference,SKU,Product,Warehouse,Delta,UnitCost,PerformedBy,MovementAt\n");
                for (var r : getMovementReport(warehouseId, null, null, fromDate, toDate, actor)) {
                    sb.append(csv(r.movementCode())).append(',').append(r.movementType()).append(',')
                            .append(csv(r.referenceCode())).append(',').append(csv(r.sku())).append(',')
                            .append(csv(r.productName())).append(',').append(csv(r.warehouseName())).append(',')
                            .append(csvNum(r.quantityDelta(), 3)).append(',').append(csvNum(r.unitCost(), 0)).append(',')
                            .append(csv(r.performedBy())).append(',').append(r.movementAt()).append('\n');
                }
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csvNum(BigDecimal value, int scale) {
        if (value == null) {
            return "0";
        }
        BigDecimal rounded = value.setScale(scale, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.compareTo(BigDecimal.ZERO) == 0 ? "0" : rounded.toPlainString();
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String safe = value;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        String escaped = safe.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    private List<Long> resolveWarehouseFilter(Long requestedWarehouseId, UserPrincipal actor) {
        if (requestedWarehouseId != null) {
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

    private String buildDateClause(String column, LocalDate fromDate, LocalDate toDate, MapSqlParameterSource params) {
        StringBuilder sb = new StringBuilder();
        if (fromDate != null) {
            params.addValue("fromTs", Timestamp.from(fromDate.atStartOfDay(ZoneOffset.UTC).toInstant()));
            sb.append(" AND ").append(column).append(" >= :fromTs");
        }
        if (toDate != null) {
            params.addValue("toTs", Timestamp.from(toDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
            sb.append(" AND ").append(column).append(" < :toTs");
        }
        return sb.toString();
    }
}
