"""Advanced Supply Chain Intelligence Engines for ISCMS AI Service."""

from collections import defaultdict
from datetime import datetime, timezone
import json
import math
import re
from typing import Any
import numpy as np

from app.schemas.intelligence import (
    AbcXyzItem,
    AbcXyzRequest,
    AbcXyzResponse,
    ExecutiveBriefingRequest,
    ExecutiveBriefingResponse,
    ExpiryRiskItem,
    ExpiryRiskRequest,
    ExpiryRiskResponse,
    ExtractedReceiptLine,
    RebalancingRequest,
    RebalancingResponse,
    RebalancingSuggestion,
    ReceiptOcrRequest,
    ReceiptOcrResponse,
    ShrinkageAuditRequest,
    ShrinkageAuditResponse,
    ShrinkagePatternFinding,
    SupplierScorecardItem,
    SupplierScorecardRequest,
    SupplierScorecardResponse,
    WhatIfRequest,
    WhatIfResponse,
    WhatIfSkuImpact,
)
from app.services.llm_client import LlmClient, serialize_safe_context


# =====================================================================
# 1. AI Expiry Risk & FEFO Optimization
# =====================================================================

def analyze_expiry_risk(req: ExpiryRiskRequest) -> ExpiryRiskResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    items: list[ExpiryRiskItem] = []

    for lot in req.lots:
        if lot.quantity_on_hand <= 0:
            continue
        days_left = lot.days_until_expiry
        expected_consumption = round(max(0.0, lot.avg_daily_demand * max(0, days_left)), 3)
        at_risk = round(max(0.0, lot.quantity_on_hand - expected_consumption), 3) if days_left > 0 else round(lot.quantity_on_hand, 3)

        if days_left <= 0:
            risk_level = "CRITICAL"
            action = "QUARANTINE_AND_DISPOSE"
            rationale = (
                f"Lô `{lot.lot_number or 'N/A'}` đã hết hạn ({lot.expiry_date}). "
                f"Cần cách ly {lot.quantity_on_hand} đơn vị và lập phiếu điều chỉnh hủy hàng."
            )
        elif at_risk <= 0:
            if days_left <= 14:
                risk_level = "LOW"
                action = "PRIORITY_FEFO"
                rationale = (
                    f"Còn {days_left} ngày trước hạn {lot.expiry_date}, nhu cầu dự kiến ({expected_consumption}) "
                    f"đủ tiêu thụ hết {lot.quantity_on_hand} đơn vị nếu ưu tiên xuất FEFO."
                )
            else:
                continue
        else:
            ratio = at_risk / max(lot.quantity_on_hand, 1e-6)
            if days_left <= 14 or ratio >= 0.65:
                risk_level = "CRITICAL" if days_left <= 14 else "HIGH"
                action = "MARKDOWN_OR_TRANSFER"
                rationale = (
                    f"Còn {days_left} ngày tới hạn ({lot.expiry_date}) nhưng chỉ ước tính bán được {expected_consumption}/{lot.quantity_on_hand} "
                    f"(dư rủi ro {at_risk}). Đề xuất xả hàng giảm giá ngay hoặc điều chuyển sang kho bán nhanh hơn."
                )
            elif days_left <= 30 or ratio >= 0.30:
                risk_level = "MEDIUM"
                action = "TRANSFER_OR_PROMOTE"
                rationale = (
                    f"Dự kiến dư {at_risk} đơn vị trước hạn {lot.expiry_date} (còn {days_left} ngày). "
                    f"Nên đẩy mạnh bán theo FEFO hoặc điều chuyển liên kho."
                )
            else:
                risk_level = "LOW"
                action = "PRIORITY_FEFO"
                rationale = (
                    f"Rủi ro nhẹ ({at_risk} đơn vị có thể tồn cận hạn {lot.expiry_date}). Theo dõi ưu tiên xuất FEFO."
                )

        est_loss = round(at_risk * lot.unit_cost, 2)
        items.append(
            ExpiryRiskItem(
                product_id=lot.product_id,
                sku=lot.sku,
                product_name=lot.product_name,
                warehouse_id=lot.warehouse_id,
                warehouse_name=lot.warehouse_name,
                lot_number=lot.lot_number or "DEFAULT",
                expiry_date=lot.expiry_date,
                days_until_expiry=days_left,
                quantity_on_hand=round(lot.quantity_on_hand, 3),
                expected_consumption=expected_consumption,
                at_risk_quantity=at_risk,
                estimated_loss_value=est_loss,
                risk_level=risk_level,
                recommended_action=action,
                rationale=rationale,
            )
        )

    rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2, "LOW": 3}
    items.sort(key=lambda x: (rank.get(x.risk_level, 9), x.days_until_expiry, -x.estimated_loss_value))

    return ExpiryRiskResponse(
        items=items,
        total_at_risk_quantity=round(sum(i.at_risk_quantity for i in items), 3),
        total_estimated_loss_value=round(sum(i.estimated_loss_value for i in items), 2),
        generated_at=now_iso,
    )


# =====================================================================
# 2. Inter-Warehouse Stock Rebalancing
# =====================================================================

def compute_rebalancing_suggestions(req: RebalancingRequest) -> RebalancingResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    by_product: dict[int, list[Any]] = defaultdict(list)
    for node in req.nodes:
        by_product[node.product_id].append(node)

    suggestions: list[RebalancingSuggestion] = []

    for product_id, nodes in by_product.items():
        if len(nodes) < 2:
            continue

        donors: list[tuple[Any, float]] = []
        receivers: list[tuple[Any, float, str]] = []

        for n in nodes:
            target_stock = max(n.min_stock_level * 1.5, n.avg_daily_demand * req.target_cover_days)
            excess_threshold = max(n.min_stock_level * 2.5, n.avg_daily_demand * req.excess_cover_days, target_stock * 1.25)

            if n.available_quantity > excess_threshold and (n.available_quantity - target_stock) >= 1.0:
                donors.append((n, round(n.available_quantity - target_stock, 3)))
            elif (n.min_stock_level > 0 and n.available_quantity <= n.min_stock_level) or (
                n.avg_daily_demand > 0 and n.available_quantity < n.avg_daily_demand * 10.0
            ):
                deficit = max(target_stock - n.available_quantity, n.min_stock_level - n.available_quantity)
                if deficit >= 1.0:
                    prio = "CRITICAL" if n.available_quantity <= 0 else ("HIGH" if n.available_quantity <= n.min_stock_level else "MEDIUM")
                    receivers.append((n, round(deficit, 3), prio))

        if not donors or not receivers:
            continue

        # Sort receivers by urgency then highest deficit; donors by largest surplus
        prio_rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2}
        receivers.sort(key=lambda r: (prio_rank.get(r[2], 9), -r[1]))
        donors_mut = [[d, surplus] for d, surplus in sorted(donors, key=lambda x: -x[1])]

        for recv_node, deficit, prio in receivers:
            remaining_need = deficit
            for donor_entry in donors_mut:
                donor_node, surplus = donor_entry
                if surplus < 1.0 or remaining_need < 1.0:
                    continue
                if donor_node.warehouse_id == recv_node.warehouse_id:
                    continue
                transfer_qty = float(math.floor(min(surplus, remaining_need)))
                if transfer_qty < 1.0:
                    continue
                donor_entry[1] = round(surplus - transfer_qty, 3)
                remaining_need = round(remaining_need - transfer_qty, 3)

                suggestions.append(
                    RebalancingSuggestion(
                        product_id=product_id,
                        sku=recv_node.sku,
                        product_name=recv_node.product_name,
                        source_warehouse_id=donor_node.warehouse_id,
                        source_warehouse_name=donor_node.warehouse_name,
                        target_warehouse_id=recv_node.warehouse_id,
                        target_warehouse_name=recv_node.warehouse_name,
                        source_available=round(donor_node.available_quantity, 3),
                        target_available=round(recv_node.available_quantity, 3),
                        suggested_transfer_qty=transfer_qty,
                        priority=prio,
                        rationale=(
                            f"Kho {donor_node.warehouse_name} đang dư tồn ({donor_node.available_quantity} đơn vị) "
                            f"trong khi {recv_node.warehouse_name} chỉ còn {recv_node.available_quantity} (min={recv_node.min_stock_level}). "
                            f"Chuyển nội bộ {int(transfer_qty)} đơn vị giúp tránh mua mới."
                        ),
                    )
                )

    prio_rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2}
    suggestions.sort(key=lambda s: (prio_rank.get(s.priority, 9), -s.suggested_transfer_qty))

    return RebalancingResponse(
        suggestions=suggestions,
        total_units_rebalanced=round(sum(s.suggested_transfer_qty for s in suggestions), 3),
        generated_at=now_iso,
    )


# =====================================================================
# 3. Supplier Scorecard & Lead-Time Prediction
# =====================================================================

def compute_supplier_scorecard(req: SupplierScorecardRequest) -> SupplierScorecardResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    results: list[SupplierScorecardItem] = []

    for s in req.suppliers:
        otif = (s.on_time_orders / s.completed_orders * 100.0) if s.completed_orders > 0 else 80.0
        fill = (min(s.total_received_qty, s.total_ordered_qty) / s.total_ordered_qty * 100.0) if s.total_ordered_qty > 0 else 85.0

        if s.lead_times_days:
            arr = np.asarray(s.lead_times_days, dtype=float)
            pred_lt = float(np.mean(arr))
            lt_std = float(np.std(arr))
        else:
            pred_lt = 5.0
            lt_std = 1.5

        price_stability = max(0.0, min(100.0, 100.0 - abs(s.price_variance_pct) * 2.5))
        lt_consistency = max(0.0, min(100.0, 100.0 - lt_std * 10.0))

        composite = round(0.40 * otif + 0.30 * fill + 0.15 * lt_consistency + 0.15 * price_stability, 1)

        if composite >= 88:
            tier = "A"
            rec = "Nhà cung cấp chiến lược: ưu tiên phân bổ đơn mua và áp dụng lead-time thực tế."
        elif composite >= 75:
            tier = "B"
            rec = "Nhà cung cấp ổn định: duy trì hợp tác, theo dõi độ biến động thời gian giao hàng."
        elif composite >= 60:
            tier = "C"
            rec = "Cần cải thiện: tăng tồn an toàn (Safety Stock) khi đặt hàng từ NCC này."
        else:
            tier = "D"
            rec = "Rủi ro cao (OTIF/Fill rate thấp): cân nhắc tìm nguồn cung thay thế dự phòng."

        results.append(
            SupplierScorecardItem(
                supplier_id=s.supplier_id,
                supplier_code=s.supplier_code,
                supplier_name=s.supplier_name,
                total_orders=s.total_orders,
                otif_rate_pct=round(otif, 1),
                fill_rate_pct=round(fill, 1),
                predicted_lead_time_days=round(pred_lt, 1),
                lead_time_std_dev=round(lt_std, 2),
                price_stability_score=round(price_stability, 1),
                composite_score=composite,
                tier=tier,
                recommendation=rec,
            )
        )

    results.sort(key=lambda x: (-x.composite_score, -x.total_orders))
    return SupplierScorecardResponse(suppliers=results, generated_at=now_iso)


# =====================================================================
# 4. ABC-XYZ Inventory Segmentation & Cycle Counting
# =====================================================================

_CYCLE_POLICY: dict[str, tuple[float, str, str]] = {
    "AX": (0.99, "WEEKLY", "Giá trị cao & nhu cầu ổn định: kiểm kê hàng tuần, đặt hàng định kỳ tự động (JIT/EOQ)."),
    "AY": (0.98, "WEEKLY", "Giá trị cao & có mùa vụ: kiểm kê hàng tuần, dùng dự báo đa mô hình & Dynamic Safety Stock."),
    "AZ": (0.95, "WEEKLY", "Giá trị cao & thất thường: kiểm kê hàng tuần, xem xét đặt theo đơn (Make-to-Order) tránh đọng vốn."),
    "BX": (0.96, "BIWEEKLY", "Giá trị trung bình & ổn định: kiểm kê 2 tuần/lần, tự động gợi ý ROP."),
    "BY": (0.95, "BIWEEKLY", "Giá trị trung bình & biến động vừa: kiểm kê 2 tuần/lần, theo dõi tồn an toàn động."),
    "BZ": (0.92, "MONTHLY", "Giá trị trung bình & khó đoán: kiểm kê hàng tháng, giữ tồn đệm vừa phải."),
    "CX": (0.92, "MONTHLY", "Giá trị thấp & ổn định: kiểm kê hàng tháng, đặt lô lớn giảm chi phí xử lý đơn."),
    "CY": (0.90, "QUARTERLY", "Giá trị thấp & biến động vừa: kiểm kê theo quý, áp dụng quy tắc min-max đơn giản."),
    "CZ": (0.85, "QUARTERLY", "Giá trị thấp & thất thường: kiểm kê theo quý, hạn chế tồn kho tránh hàng chết (slow-moving)."),
}


def compute_abc_xyz(req: AbcXyzRequest) -> AbcXyzResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    if not req.items:
        return AbcXyzResponse(items=[], segment_counts={}, generated_at=now_iso)

    enriched = []
    for item in req.items:
        val = item.annual_consumption_value if item.annual_consumption_value > 0 else item.current_stock_value
        enriched.append((item, max(0.0, float(val))))

    enriched.sort(key=lambda x: -x[1])
    total_val = sum(v for _, v in enriched)

    items_out: list[AbcXyzItem] = []
    segment_counts: dict[str, int] = defaultdict(int)
    cum_val = 0.0

    for item, val in enriched:
        cum_val += val
        share_pct = (val / total_val * 100.0) if total_val > 0 else 0.0
        cum_pct = (cum_val / total_val * 100.0) if total_val > 0 else 100.0

        if cum_pct <= 80.0 or (len(items_out) == 0 and total_val > 0):
            abc = "A"
        elif cum_pct <= 95.0:
            abc = "B"
        else:
            abc = "C"

        if item.daily_demands and len(item.daily_demands) >= 3:
            arr = np.asarray(item.daily_demands, dtype=float)
            mean_d = float(np.mean(arr))
            std_d = float(np.std(arr))
            cv = (std_d / mean_d) if mean_d > 1e-6 else 1.5
        else:
            cv = 1.2

        if cv < 0.5:
            xyz = "X"
        elif cv <= 1.0:
            xyz = "Y"
        else:
            xyz = "Z"

        seg = f"{abc}{xyz}"
        service_lvl, freq, note = _CYCLE_POLICY[seg]
        segment_counts[seg] += 1

        items_out.append(
            AbcXyzItem(
                product_id=item.product_id,
                sku=item.sku,
                product_name=item.product_name,
                category_name=item.category_name,
                annual_value=round(val, 2),
                value_share_pct=round(share_pct, 2),
                cumulative_share_pct=round(cum_pct, 2),
                demand_cv=round(cv, 2),
                abc_class=abc,
                xyz_class=xyz,
                segment=seg,
                recommended_service_level=service_lvl,
                cycle_count_frequency=freq,
                policy_note=note,
            )
        )

    return AbcXyzResponse(
        items=items_out,
        segment_counts=dict(sorted(segment_counts.items())),
        generated_at=now_iso,
    )


# =====================================================================
# 5. Supply Chain What-If Simulator
# =====================================================================

def simulate_what_if(req: WhatIfRequest) -> WhatIfResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    impacts: list[WhatIfSkuImpact] = []

    for item in req.items:
        base_d = max(0.0, item.avg_daily_demand)
        sim_d = base_d * req.demand_multiplier
        sim_lt = max(1, item.lead_time_days + req.lead_time_delta_days)

        net_pos = item.available_quantity + item.incoming_quantity
        base_dos = round(item.available_quantity / base_d, 1) if base_d > 1e-6 else None
        sim_dos = round(item.available_quantity / sim_d, 1) if sim_d > 1e-6 else None

        needed_over_horizon = sim_d * (req.horizon_days + sim_lt * 0.35)
        shortfall = round(max(0.0, needed_over_horizon - net_pos), 2)
        will_stockout = (sim_dos is not None and sim_dos < sim_lt) or shortfall > 0

        if not will_stockout and shortfall <= 0:
            continue

        if sim_dos is not None and sim_dos <= max(3.0, sim_lt * 0.5):
            risk = "CRITICAL"
        elif sim_dos is not None and sim_dos <= sim_lt:
            risk = "HIGH"
        else:
            risk = "MEDIUM"

        budget = round(shortfall * item.unit_cost, 2)
        impacts.append(
            WhatIfSkuImpact(
                product_id=item.product_id,
                sku=item.sku,
                product_name=item.product_name,
                warehouse_id=item.warehouse_id,
                warehouse_name=item.warehouse_name,
                baseline_days_of_supply=base_dos,
                simulated_days_of_supply=sim_dos,
                will_stockout=will_stockout,
                additional_order_qty=shortfall,
                estimated_budget_impact=budget,
                risk_level=risk,
            )
        )

    rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2}
    impacts.sort(key=lambda x: (rank.get(x.risk_level, 9), x.simulated_days_of_supply or 9999.0))

    total_units = round(sum(i.additional_order_qty for i in impacts), 2)
    total_budget = round(sum(i.estimated_budget_impact for i in impacts), 2)
    pct_change = round((req.demand_multiplier - 1.0) * 100.0, 1)
    sign = "+" if pct_change >= 0 else ""
    lt_sign = "+" if req.lead_time_delta_days >= 0 else ""

    summary = (
        f"Kịch bản nhu cầu {sign}{pct_change}% & lead-time {lt_sign}{req.lead_time_delta_days} ngày "
        f"(tầm nhìn {req.horizon_days} ngày): phát hiện {len(impacts)} SKU/kho có nguy cơ thiếu hụt, "
        f"cần nhập bổ sung {total_units:,.0f} đơn vị (ước tính ngân sách {total_budget:,.0f} đ)."
    )

    return WhatIfResponse(
        demand_multiplier=req.demand_multiplier,
        lead_time_delta_days=req.lead_time_delta_days,
        horizon_days=req.horizon_days,
        at_risk_sku_count=len(impacts),
        total_additional_units=total_units,
        total_budget_impact=total_budget,
        impacts=impacts[:50],
        summary=summary,
        generated_at=now_iso,
    )


# =====================================================================
# 6. Audit & Shrinkage Intelligence
# =====================================================================

def analyze_shrinkage(req: ShrinkageAuditRequest) -> ShrinkageAuditResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    loss_events = [e for e in req.events if e.variance_quantity < 0]
    if not loss_events:
        return ShrinkageAuditResponse(findings=[], total_loss_value=0.0, generated_at=now_iso)

    findings: list[ShrinkagePatternFinding] = []
    total_loss_value = round(sum(abs(e.variance_quantity) * e.unit_cost for e in loss_events), 2)

    # Pattern 1: Repeated loss on same (warehouse, sku)
    by_sku_wh: dict[tuple[int, str], list[Any]] = defaultdict(list)
    for e in loss_events:
        by_sku_wh[(e.warehouse_id, e.sku)].append(e)

    for (wh_id, sku), evs in by_sku_wh.items():
        loss_qty = round(sum(abs(x.variance_quantity) for x in evs), 3)
        loss_val = round(sum(abs(x.variance_quantity) * x.unit_cost for x in evs), 2)
        if len(evs) >= 2 or loss_val >= 5_000_000:
            sev = "CRITICAL" if (len(evs) >= 4 or loss_val >= 20_000_000) else ("HIGH" if len(evs) >= 3 or loss_val >= 10_000_000 else "MEDIUM")
            findings.append(
                ShrinkagePatternFinding(
                    pattern_type="REPEATED_SKU_LOSS",
                    severity=sev,
                    warehouse_id=wh_id,
                    warehouse_name=evs[0].warehouse_name,
                    sku=sku,
                    actor_username=None,
                    occurrence_count=len(evs),
                    total_loss_quantity=loss_qty,
                    estimated_loss_value=loss_val,
                    description=(
                        f"Mã `{sku}` tại kho {evs[0].warehouse_name} ghi nhận {len(evs)} lần thất thoát/điều chỉnh âm "
                        f"với tổng lượng hụt {loss_qty} (ước tính {loss_val:,.0f} đ)."
                    ),
                    recommendation="Kiểm kê đột xuất khu vực lưu trữ mã hàng này và đối chiếu camera/chứng từ xuất nhập.",
                )
            )

    # Pattern 2: Actor with repeated negative adjustments
    by_actor: dict[str, list[Any]] = defaultdict(list)
    for e in loss_events:
        if e.actor_username:
            by_actor[e.actor_username].append(e)

    for actor, evs in by_actor.items():
        if len(evs) >= 3:
            loss_qty = round(sum(abs(x.variance_quantity) for x in evs), 3)
            loss_val = round(sum(abs(x.variance_quantity) * x.unit_cost for x in evs), 2)
            sev = "HIGH" if len(evs) >= 5 else "MEDIUM"
            findings.append(
                ShrinkagePatternFinding(
                    pattern_type="REPEATED_ACTOR_ADJUSTMENT",
                    severity=sev,
                    warehouse_id=evs[0].warehouse_id,
                    warehouse_name=evs[0].warehouse_name,
                    sku=None,
                    actor_username=actor,
                    occurrence_count=len(evs),
                    total_loss_quantity=loss_qty,
                    estimated_loss_value=loss_val,
                    description=(
                        f"Tài khoản `{actor}` phát sinh {len(evs)} lượt điều chỉnh giảm / chênh lệch âm "
                        f"(tổng {loss_qty} đơn vị, ước tính {loss_val:,.0f} đ)."
                    ),
                    recommendation="Rà soát nhật ký Audit Log và quy trình kiểm đếm đối với các phiếu liên quan.",
                )
            )

    rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2}
    findings.sort(key=lambda f: (rank.get(f.severity, 9), -f.estimated_loss_value))
    return ShrinkageAuditResponse(findings=findings, total_loss_value=total_loss_value, generated_at=now_iso)


# =====================================================================
# 7. Role-Based Executive Briefing
# =====================================================================

def generate_executive_briefing(req: ExecutiveBriefingRequest) -> ExecutiveBriefingResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    m = req.metrics or {}
    open_alerts = int(m.get("open_alerts", 0) or 0)
    critical_alerts = int(m.get("critical_alerts", 0) or 0)
    low_stock = int(m.get("low_stock_count", 0) or 0)
    expiring_lots = int(m.get("expiring_lots_count", 0) or 0)
    pending_pos = int(m.get("pending_pos", 0) or 0)
    open_sos = int(m.get("open_sos", 0) or 0)
    rebalance_ops = int(m.get("rebalance_opportunities", 0) or 0)

    role_label = ", ".join(req.roles) if req.roles else "Nhân sự vận hành"
    headline = f"Bản tin điều hành kho — {req.warehouse_scope_label} ({role_label})"

    bullets: list[str] = []
    if critical_alerts > 0 or low_stock > 0:
        bullets.append(
            f"Ưu tiên xử lý **{critical_alerts}** cảnh báo nghiêm trọng và **{low_stock}** mặt hàng tồn thấp/hết hàng."
        )
    if expiring_lots > 0:
        bullets.append(
            f"Có **{expiring_lots}** lô hàng sắp hết hạn trong 60 ngày tới — kiểm tra tab Rủi ro hết hạn FEFO để tránh hủy hàng."
        )
    if pending_pos > 0 or open_sos > 0:
        bullets.append(
            f"Chứng từ chờ xử lý: **{pending_pos}** đơn mua (PO) chờ duyệt và **{open_sos}** đơn bán (SO) chưa xuất kho xong."
        )
    if rebalance_ops > 0:
        bullets.append(
            f"Phát hiện **{rebalance_ops}** cơ hội điều chuyển tồn kho nội bộ giữa các kho để tiết kiệm chi phí nhập mới."
        )
    if not bullets:
        bullets.append("Hệ thống tồn kho đang ở trạng thái ổn định, chưa phát hiện cảnh báo khẩn cấp mới.")

    deterministic_summary = (
        f"Xin chào **{req.username}**. Hiện tại phạm vi **{req.warehouse_scope_label}** ghi nhận "
        f"**{open_alerts}** cảnh báo mở ({critical_alerts} nghiêm trọng), **{low_stock}** mã tồn thấp, "
        f"**{expiring_lots}** lô cận hạn và **{pending_pos}** PO chờ duyệt."
    )

    llm_client = LlmClient()
    if llm_client.is_configured:
        sys_prompt = (
            "Bạn là Giám đốc chuỗi cung ứng AI của ISCMS. Hãy viết 1 đoạn tóm tắt điều hành ngắn gọn (3-4 câu tiếng Việt, "
            "chỉ dùng đúng số liệu từ JSON, không bịa số) phù hợp với vai trò người dùng."
        )
        user_prompt = f"Dữ liệu thực tế:\n{serialize_safe_context({'user': req.username, 'roles': req.roles, 'scope': req.warehouse_scope_label, 'metrics': m})}"
        llm_text = llm_client.generate(sys_prompt, user_prompt)
        if llm_text:
            return ExecutiveBriefingResponse(
                headline=headline,
                summary=llm_text,
                priority_bullets=bullets,
                llm_used=True,
                llm_provider=llm_client.settings.llm_provider.strip().lower(),
                generated_at=now_iso,
            )

    return ExecutiveBriefingResponse(
        headline=headline,
        summary=deterministic_summary,
        priority_bullets=bullets,
        llm_used=False,
        llm_provider="deterministic-fallback",
        generated_at=now_iso,
    )


# =====================================================================
# 8. AI OCR / Vision Receipt Verification
# =====================================================================

_LINE_PATTERNS = [
    # Example: SKU-001 | 50 | LOT-2026A | 2027-06-30  OR  SKU-001, 50, LOT-A, 2027-06-30
    re.compile(
        r"(?P<sku>[A-Za-z0-9][A-Za-z0-9_-]{2,31})\s*[,|;\t]\s*(?P<qty>\d+(?:\.\d+)?)"
        r"(?:\s*[,|;\t]\s*(?P<lot>[A-Za-z0-9_-]+))?(?:\s*[,|;\t]\s*(?P<exp>\d{4}-\d{2}-\d{2}))?"
    ),
    # Example: SKU-001 x 50 (lot: LOT1, exp: 2027-01-01)
    re.compile(
        r"(?P<sku>[A-Za-z0-9][A-Za-z0-9_-]{2,31})\s*(?:x|:|-|\s)\s*(?P<qty>\d+(?:\.\d+)?)\s*(?:pcs|cai|hop|thung|unit|sp|dv)?",
        re.IGNORECASE,
    ),
]


def _parse_text_lines(raw_text: str) -> list[dict[str, Any]]:
    parsed: list[dict[str, Any]] = []
    for raw_line in raw_text.splitlines():
        line = raw_line.strip()
        if not line:
            continue
        for pat in _LINE_PATTERNS:
            m = pat.search(line)
            if m:
                parsed.append(
                    {
                        "sku": m.group("sku").upper(),
                        "quantity": float(m.group("qty")),
                        "lot_number": m.groupdict().get("lot"),
                        "expiry_date": m.groupdict().get("exp"),
                    }
                )
                break
    return parsed


def _extract_json_array(text: str) -> list[dict[str, Any]]:
    start = text.find("[")
    end = text.rfind("]")
    if start == -1 or end == -1 or end <= start:
        return []
    try:
        data = json.loads(text[start : end + 1])
        return [x for x in data if isinstance(x, dict)] if isinstance(data, list) else []
    except json.JSONDecodeError:
        return []


def parse_receipt_document(req: ReceiptOcrRequest) -> ReceiptOcrResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    extracted_raw: list[dict[str, Any]] = []
    method = "structured-text-parser"
    notes = "Trích xuất tự động từ văn bản chứng từ và đối chiếu với PO."

    llm_client = LlmClient()
    if req.image_base64 and llm_client.is_configured:
        sys_prompt = (
            "Bạn là hệ thống OCR chứng từ nhập kho. Trích xuất danh sách hàng hóa từ ảnh phiếu giao hàng/hóa đơn "
            "thành JSON array thuần: [{\"sku\": \"...\", \"product_name\": \"...\", \"quantity\": 10, \"lot_number\": \"...\", \"expiry_date\": \"YYYY-MM-DD\"}]. "
            "Chỉ trả về JSON array, không giải thích thêm."
        )
        vision_out = llm_client.generate_with_image(
            sys_prompt,
            f"Trích xuất các dòng hàng hóa cho đơn {req.po_number or 'nhập kho'}.",
            req.image_base64,
            req.mime_type or "image/jpeg",
        )
        if vision_out:
            extracted_raw = _extract_json_array(vision_out)
            method = f"vision-llm:{llm_client.settings.llm_provider.strip().lower()}"
            notes = "Trích xuất trực tiếp từ hình ảnh chứng từ bằng Vision LLM."

    if not extracted_raw and req.raw_text:
        extracted_raw = _parse_text_lines(req.raw_text)
        method = "structured-text-parser"
    elif not extracted_raw and req.image_base64 and not llm_client.is_configured:
        method = "vision-not-configured"
        notes = (
            "Chưa cấu hình Vision LLM (LLM_PROVIDER=gemini hoặc openai với API key). "
            "Bạn có thể cấu hình LLM_API_KEY hoặc dán nội dung văn bản phiếu giao hàng để đối chiếu ngay."
        )

    expected_by_sku = {e.sku.upper(): e for e in req.expected_lines}
    seen_skus: set[str] = set()
    lines_out: list[ExtractedReceiptLine] = []

    for item in extracted_raw:
        sku = str(item.get("sku") or "").strip().upper()
        if not sku:
            continue
        try:
            qty = float(item.get("quantity") or 0)
        except (TypeError, ValueError):
            qty = 0.0
        seen_skus.add(sku)
        exp_line = expected_by_sku.get(sku)

        if exp_line is None:
            status = "UNEXPECTED_SKU" if expected_by_sku else "MATCHED"
            lines_out.append(
                ExtractedReceiptLine(
                    sku=sku,
                    product_name=item.get("product_name"),
                    extracted_quantity=qty,
                    lot_number=item.get("lot_number"),
                    expiry_date=item.get("expiry_date"),
                    expected_quantity=None,
                    matched_product_id=None,
                    match_status=status,
                )
            )
        else:
            status = "MATCHED" if abs(qty - exp_line.remaining_quantity) < 1e-3 else "QUANTITY_MISMATCH"
            lines_out.append(
                ExtractedReceiptLine(
                    sku=sku,
                    product_name=exp_line.product_name,
                    extracted_quantity=qty,
                    lot_number=item.get("lot_number"),
                    expiry_date=item.get("expiry_date"),
                    expected_quantity=exp_line.remaining_quantity,
                    matched_product_id=exp_line.product_id,
                    match_status=status,
                )
            )

    for sku, exp_line in expected_by_sku.items():
        if sku not in seen_skus:
            lines_out.append(
                ExtractedReceiptLine(
                    sku=sku,
                    product_name=exp_line.product_name,
                    extracted_quantity=0.0,
                    lot_number=None,
                    expiry_date=None,
                    expected_quantity=exp_line.remaining_quantity,
                    matched_product_id=exp_line.product_id,
                    match_status="MISSING_FROM_DOC",
                )
            )

    discrepancies = sum(1 for ln in lines_out if ln.match_status != "MATCHED")
    return ReceiptOcrResponse(
        po_number=req.po_number,
        lines=lines_out,
        discrepancy_count=discrepancies,
        extraction_method=method,
        notes=notes,
        generated_at=now_iso,
    )
