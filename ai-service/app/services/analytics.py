import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest
from sklearn.linear_model import LinearRegression

from app.schemas.ai import (
    AnomalyFinding,
    AnomalyRequest,
    AnomalyResponse,
    AssistantRequest,
    AssistantResponse,
    ForecastDayItem,
    ForecastRequest,
    ForecastResponse,
    ReorderRecommendationItem,
    ReorderRequest,
    ReorderResponse,
)


def compute_forecast(req: ForecastRequest) -> ForecastResponse:
    horizon = req.horizon_days if req.horizon_days in (7, 14, 30) else 7
    if not req.history:
        daily_zero = [ForecastDayItem(day_index=i + 1, predicted_quantity=0.0) for i in range(horizon)]
        return ForecastResponse(
            product_id=req.product_id,
            sku=req.sku,
            warehouse_id=req.warehouse_id,
            horizon_days=horizon,
            predicted_total_demand=0.0,
            daily_average_demand=0.0,
            confidence_score=0.30,
            method="zero-history-fallback",
            daily_forecast=daily_zero,
        )

    df = pd.DataFrame([p.model_dump() for p in req.history])
    df["qty"] = df["outbound_quantity"].astype(float)
    y = df["qty"].to_numpy()
    mean_qty = float(np.mean(y))

    if len(y) >= 3:
        x = np.arange(len(y)).reshape(-1, 1)
        model = LinearRegression()
        model.fit(x, y)
        future_x = np.arange(len(y), len(y) + horizon).reshape(-1, 1)
        preds = model.predict(future_x)
        # Blend linear trend with historical mean and clamp non-negative
        blended = np.maximum(0.0, 0.5 * preds + 0.5 * mean_qty)
        method = "linear-regression-moving-avg-blend"
        confidence = min(0.92, round(0.55 + 0.02 * len(y), 2))
    else:
        blended = np.full(horizon, max(0.0, mean_qty))
        method = "simple-moving-average"
        confidence = 0.45

    daily_items = [
        ForecastDayItem(day_index=i + 1, predicted_quantity=round(float(val), 3))
        for i, val in enumerate(blended)
    ]
    total_pred = round(sum(item.predicted_quantity for item in daily_items), 3)
    daily_avg = round(total_pred / horizon, 3)

    return ForecastResponse(
        product_id=req.product_id,
        sku=req.sku,
        warehouse_id=req.warehouse_id,
        horizon_days=horizon,
        predicted_total_demand=total_pred,
        daily_average_demand=daily_avg,
        confidence_score=confidence,
        method=method,
        daily_forecast=daily_items,
    )


def compute_reorder_recommendations(req: ReorderRequest) -> ReorderResponse:
    recommendations: list[ReorderRecommendationItem] = []

    for c in req.candidates:
        reorder_point = round(c.avg_daily_demand * c.lead_time_days + c.min_stock_level, 3)
        if c.available_quantity > reorder_point and c.available_quantity > c.min_stock_level:
            continue

        target_stock = round(c.avg_daily_demand * (c.lead_time_days + 14) + c.min_stock_level, 3)
        order_qty = round(max(1.0, target_stock - c.available_quantity), 3)
        days_supply = round(c.available_quantity / c.avg_daily_demand, 1) if c.avg_daily_demand > 0 else None

        if c.available_quantity <= 0:
            urgency = "CRITICAL"
        elif c.available_quantity <= c.min_stock_level:
            urgency = "HIGH"
        else:
            urgency = "MEDIUM"

        rationale = (
            f"Available ({c.available_quantity}) is at/below reorder point ({reorder_point}) "
            f"with avg daily demand {round(c.avg_daily_demand, 2)} and lead time {c.lead_time_days}d."
        )

        recommendations.append(
            ReorderRecommendationItem(
                product_id=c.product_id,
                sku=c.sku,
                product_name=c.product_name,
                warehouse_id=c.warehouse_id,
                available_quantity=c.available_quantity,
                reorder_point=reorder_point,
                days_of_supply=days_supply,
                recommended_order_quantity=order_qty,
                urgency=urgency,
                suggested_supplier_id=c.preferred_supplier_id,
                suggested_supplier_name=c.preferred_supplier_name,
                rationale=rationale,
            )
        )

    urgency_rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2}
    recommendations.sort(key=lambda r: (urgency_rank.get(r.urgency, 9), r.available_quantity))
    return ReorderResponse(recommendations=recommendations)


def detect_anomalies(req: AnomalyRequest) -> AnomalyResponse:
    findings: list[AnomalyFinding] = []

    if len(req.movements) >= 5:
        df = pd.DataFrame([m.model_dump() for m in req.movements])
        df["abs_qty"] = df["quantity"].abs().astype(float)
        values = df[["abs_qty"]].to_numpy()
        mean_val = float(np.mean(values))
        std_val = float(np.std(values))

        iso = IsolationForest(contamination=0.15, random_state=42)
        preds = iso.fit_predict(values)

        for idx, pred in enumerate(preds):
            row = req.movements[idx]
            qty = abs(float(row.quantity))
            if pred == -1 and qty > mean_val + max(std_val, 1.0):
                findings.append(
                    AnomalyFinding(
                        anomaly_type="ABNORMAL_MOVEMENT",
                        severity="HIGH" if qty > mean_val + 2 * max(std_val, 1.0) else "MEDIUM",
                        product_id=row.product_id,
                        sku=row.sku,
                        warehouse_id=row.warehouse_id,
                        metric_value=qty,
                        description=(
                            f"Unusual {row.movement_type} quantity ({qty}) vs historical mean "
                            f"{round(mean_val, 2)} at {row.movement_at}."
                        ),
                    )
                )

    for s in req.slow_moving_candidates:
        if s.on_hand > 0 and s.days_since_last_outbound >= 30:
            findings.append(
                AnomalyFinding(
                    anomaly_type="SLOW_MOVING",
                    severity="MEDIUM" if s.days_since_last_outbound < 60 else "HIGH",
                    product_id=s.product_id,
                    sku=s.sku,
                    warehouse_id=s.warehouse_id,
                    metric_value=float(s.days_since_last_outbound),
                    description=(
                        f"Product '{s.product_name}' has {s.on_hand} units on hand with "
                        f"{s.days_since_last_outbound} days since last outbound movement."
                    ),
                )
            )

    return AnomalyResponse(anomalies=findings)


def answer_assistant(req: AssistantRequest) -> AssistantResponse:
    q = req.question.lower()
    parts: list[str] = []
    suggestions: list[str] = []

    if req.denied_scopes:
        parts.append(
            "Restricted data excluded per your RBAC permissions: " + ", ".join(req.denied_scopes) + "."
        )

    if ("stock" in q or "inventory" in q or "tồn" in q or not parts) and "INVENTORY" in req.allowed_scopes:
        inv = req.inventory_summary
        parts.append(
            f"Inventory status: {inv.get('total_skus', 0)} active SKUs, "
            f"low-stock count={inv.get('low_stock_count', 0)}, "
            f"out-of-stock count={inv.get('out_of_stock_count', 0)}, "
            f"total valuation={inv.get('total_value', 0)}."
        )
        if inv.get("low_stock_count", 0) > 0:
            suggestions.append("Review Smart Reorder Recommendations for low-stock SKUs.")

    if ("purchase" in q or "po" in q or "mua" in q or "supplier" in q) and "PURCHASE" in req.allowed_scopes:
        po = req.purchase_summary
        parts.append(
            f"Purchase summary: total POs={po.get('total_orders', 0)}, "
            f"pending approval={po.get('pending_orders', 0)}, "
            f"approved/receiving={po.get('open_orders', 0)}."
        )
        if po.get("pending_orders", 0) > 0:
            suggestions.append("Managers can review pending Purchase Orders awaiting maker-checker approval.")

    if ("sale" in q or "so" in q or "bán" in q or "customer" in q) and "SALES" in req.allowed_scopes:
        so = req.sales_summary
        parts.append(
            f"Sales summary: total SOs={so.get('total_orders', 0)}, "
            f"pending approval={so.get('pending_orders', 0)}, "
            f"shipped/completed={so.get('fulfilled_orders', 0)}."
        )

    if ("report" in q or "báo cáo" in q or "kpi" in q) and "REPORT" in req.allowed_scopes:
        rpt = req.report_summary
        parts.append(
            f"KPI summary: recent inbound={rpt.get('inbound_qty', 0)}, recent outbound={rpt.get('outbound_qty', 0)}."
        )

    if not parts:
        parts.append("No authorized operational metrics matched your question under current permissions.")

    return AssistantResponse(
        answer=" ".join(parts),
        used_scopes=req.allowed_scopes,
        denied_scopes=req.denied_scopes,
        suggestions=suggestions,
    )
