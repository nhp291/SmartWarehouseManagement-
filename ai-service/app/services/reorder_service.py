import math
from datetime import datetime, timezone

from app.schemas.reorder import (
    ReorderRecommendationItem,
    ReorderRequest,
    ReorderResponse,
)
from app.utils.validation import safe_float


def _z_score_for_service_level(service_level: float) -> float:
    """Approximate standard normal quantile Z for common inventory service levels."""
    if service_level >= 0.99:
        return 2.326
    if service_level >= 0.98:
        return 2.054
    if service_level >= 0.95:
        return 1.645
    if service_level >= 0.90:
        return 1.282
    if service_level >= 0.85:
        return 1.036
    return 0.842


def _compute_eoq(avg_daily_demand: float, unit_cost: float | None, ordering_cost: float = 150_000.0, holding_rate: float = 0.22) -> float | None:
    if avg_daily_demand <= 1e-6 or not unit_cost or unit_cost <= 0:
        return None
    annual_demand = avg_daily_demand * 365.0
    holding_cost = unit_cost * holding_rate
    if holding_cost <= 0:
        return None
    return round(math.sqrt((2.0 * annual_demand * ordering_cost) / holding_cost), 1)


def compute_reorder_recommendations(req: ReorderRequest) -> ReorderResponse:
    recommendations: list[ReorderRecommendationItem] = []
    skipped_due_to_incoming = 0
    now_iso = datetime.now(timezone.utc).isoformat()
    review_days = max(1, req.review_period_days)

    for c in req.candidates:
        available = max(0.0, safe_float(c.available_quantity))
        current_stock = (
            max(0.0, safe_float(c.current_stock))
            if c.current_stock is not None
            else round(available + max(0.0, safe_float(c.reserved_stock)), 3)
        )
        incoming = max(0.0, safe_float(c.incoming_quantity))
        min_stock = max(0.0, safe_float(c.min_stock_level))
        avg_demand = max(0.0, safe_float(c.avg_daily_demand))
        lead_time = c.lead_time_days if c.lead_time_days and c.lead_time_days > 0 else 5
        lt_std = max(0.0, safe_float(c.lead_time_std_dev)) if c.lead_time_std_dev is not None else 0.0
        demand_std = max(0.0, safe_float(c.demand_std_dev)) if c.demand_std_dev is not None else (avg_demand * 0.35)

        # Do not invent reorder suggestions when there is neither minimum threshold nor demand signal
        if min_stock <= 0 and avg_demand <= 0:
            continue

        z = _z_score_for_service_level(c.service_level)
        dynamic_ss = round(z * math.sqrt(lead_time * (demand_std ** 2) + (avg_demand ** 2) * (lt_std ** 2)), 3)

        if c.safety_stock is not None and c.demand_std_dev is None and c.lead_time_std_dev is None:
            safety_stock = max(0.0, safe_float(c.safety_stock))
            ss_method = "MIN_STOCK_FLOOR"
        else:
            safety_stock = max(min_stock, dynamic_ss)
            ss_method = "DYNAMIC_STATISTICAL" if dynamic_ss >= min_stock and dynamic_ss > 0 else "MIN_STOCK_FLOOR"

        lead_time_demand = round(avg_demand * lead_time, 3)
        forecast_demand = (
            round(max(0.0, safe_float(c.forecast_demand)), 3)
            if c.forecast_demand is not None
            else round(avg_demand * (lead_time + review_days), 3)
        )

        reorder_point = round(max(min_stock, lead_time_demand + safety_stock), 3)
        net_position = round(available + incoming, 3)

        if net_position > reorder_point and net_position > min_stock:
            if available <= reorder_point and incoming > 0:
                skipped_due_to_incoming += 1
            continue

        eoq = _compute_eoq(avg_demand, c.unit_cost)
        target_stock = round(max(reorder_point, forecast_demand + safety_stock), 3)
        raw_order_qty = round(max(0.0, target_stock - net_position), 3)
        order_qty = max(raw_order_qty, eoq) if eoq and raw_order_qty > 0 and eoq < raw_order_qty * 2.5 else raw_order_qty
        if c.min_order_qty and c.min_order_qty > 0:
            order_qty = max(order_qty, float(c.min_order_qty))
        if c.order_multiple and c.order_multiple > 1:
            order_qty = float(math.ceil(order_qty / c.order_multiple) * c.order_multiple)
        if order_qty < 1.0 and net_position <= reorder_point:
            order_qty = float(math.ceil(max(1.0, target_stock - net_position)))

        if order_qty <= 0:
            continue

        days_supply = round(available / avg_demand, 1) if avg_demand > 1e-6 else None

        if available <= 0 and incoming <= 0:
            urgency = "CRITICAL"
        elif net_position <= min_stock or (days_supply is not None and days_supply <= lead_time):
            urgency = "HIGH"
        elif net_position <= reorder_point:
            urgency = "MEDIUM"
        else:
            urgency = "LOW"

        supplier_note = (
            f"NCC gợi ý: {c.preferred_supplier_name}"
            if c.preferred_supplier_name
            else "Chưa có NCC ưu tiên gần nhất"
        )
        lead_note = (
            f"Lead time {lead_time} ngày (σ={round(lt_std, 1)})"
            if c.lead_time_days is not None
            else f"Lead time mặc định {lead_time} ngày"
        )
        eoq_note = f", EOQ={eoq}" if eoq else ""
        rationale = (
            f"Khả dụng {available}, đang chờ nhập {incoming} (tổng vị thế {net_position}) "
            f"thấp hơn điểm đặt hàng ROP {reorder_point} (nhu cầu TB {round(avg_demand, 2)}/ngày, "
            f"safety stock {safety_stock} [{ss_method}], {lead_note}{eoq_note}). Đề xuất nhập {order_qty}. {supplier_note}."
        )

        recommendations.append(
            ReorderRecommendationItem(
                product_id=c.product_id,
                sku=c.sku,
                product_name=c.product_name,
                warehouse_id=c.warehouse_id,
                warehouse_name=c.warehouse_name,
                unit_code=c.unit_code,
                current_stock=current_stock,
                reserved_stock=max(0.0, safe_float(c.reserved_stock)),
                available_quantity=available,
                incoming_quantity=incoming,
                min_stock_level=min_stock,
                safety_stock=safety_stock,
                forecast_demand=forecast_demand,
                reorder_point=reorder_point,
                days_of_supply=days_supply,
                recommended_order_quantity=round(order_qty, 3),
                urgency=urgency,
                suggested_supplier_id=c.preferred_supplier_id,
                suggested_supplier_name=c.preferred_supplier_name,
                lead_time_days=lead_time,
                safety_stock_method=ss_method,
                eoq_quantity=eoq,
                rationale=rationale,
                generated_at=now_iso,
            )
        )

    urgency_rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2, "LOW": 3}
    recommendations.sort(key=lambda r: (urgency_rank.get(r.urgency, 9), r.available_quantity))

    return ReorderResponse(
        recommendations=recommendations,
        skipped_covered_by_incoming=skipped_due_to_incoming,
        generated_at=now_iso,
    )
