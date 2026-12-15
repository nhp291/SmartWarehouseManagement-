import math
from datetime import datetime, timezone

from app.schemas.reorder import (
    ReorderRecommendationItem,
    ReorderRequest,
    ReorderResponse,
)
from app.utils.validation import safe_float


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

        # Do not invent reorder suggestions when there is neither minimum threshold nor demand signal
        if min_stock <= 0 and avg_demand <= 0:
            continue

        safety_stock = (
            max(0.0, safe_float(c.safety_stock))
            if c.safety_stock is not None
            else max(min_stock, round(avg_demand * 2.0, 3))
        )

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

        target_stock = round(max(reorder_point, forecast_demand + safety_stock), 3)
        order_qty = round(max(0.0, target_stock - net_position), 3)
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
            f"Lead time {lead_time} ngày"
            if c.lead_time_days is not None
            else f"Lead time mặc định {lead_time} ngày"
        )
        rationale = (
            f"Khả dụng {available}, đang chờ nhập {incoming} (tổng vị thế {net_position}) "
            f"thấp hơn điểm đặt hàng ROP {reorder_point} (nhu cầu TB {round(avg_demand, 2)}/ngày, "
            f"safety stock {safety_stock}, {lead_note}). Đề xuất nhập {order_qty}. {supplier_note}."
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
                recommended_order_quantity=order_qty,
                urgency=urgency,
                suggested_supplier_id=c.preferred_supplier_id,
                suggested_supplier_name=c.preferred_supplier_name,
                lead_time_days=lead_time,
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
