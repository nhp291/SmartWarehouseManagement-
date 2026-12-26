from datetime import datetime, timezone
import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest

from app.schemas.anomaly import AnomalyFinding, AnomalyRequest


def detect_stock_rule_anomalies(req: AnomalyRequest, detected_at: str) -> list[AnomalyFinding]:
    findings: list[AnomalyFinding] = []
    for item in req.stock_items:
        # 1. Out of stock
        if item.available <= 0 and (item.min_stock_level > 0 or item.avg_daily_demand > 0):
            findings.append(
                AnomalyFinding(
                    anomaly_type="OUT_OF_STOCK",
                    severity="CRITICAL",
                    product_id=item.product_id,
                    sku=item.sku,
                    product_name=item.product_name,
                    warehouse_id=item.warehouse_id,
                    warehouse_name=item.warehouse_name,
                    metric_value=float(item.available),
                    expected_value=float(item.min_stock_level),
                    description=(
                        f"Sản phẩm {item.product_name} ({item.sku}) đã hết tồn khả dụng "
                        f"(tồn thực tế {item.on_hand}, giữ chỗ {item.reserved})."
                    ),
                    recommendation="Kiểm tra phiếu nhập chờ xác nhận hoặc tạo đề xuất đặt mua khẩn cấp.",
                    detected_at=detected_at,
                )
            )
            continue

        # 2. Low stock
        if item.min_stock_level > 0 and item.available <= item.min_stock_level:
            severity = "HIGH" if item.available <= 0.5 * item.min_stock_level else "MEDIUM"
            findings.append(
                AnomalyFinding(
                    anomaly_type="LOW_STOCK",
                    severity=severity,
                    product_id=item.product_id,
                    sku=item.sku,
                    product_name=item.product_name,
                    warehouse_id=item.warehouse_id,
                    warehouse_name=item.warehouse_name,
                    metric_value=float(item.available),
                    expected_value=float(item.min_stock_level),
                    description=(
                        f"Tồn khả dụng ({item.available}) thấp hơn hoặc bằng mức tối thiểu ({item.min_stock_level})."
                    ),
                    recommendation="Xem xét tạo đơn mua bổ sung trong tab Gợi ý nhập hàng.",
                    detected_at=detected_at,
                )
            )

        # 3. Overstock
        if item.on_hand > 0:
            overstock_threshold = max(
                item.min_stock_level * 3.0 if item.min_stock_level > 0 else 0.0,
                item.avg_daily_demand * float(req.overstock_days),
            )
            if overstock_threshold > 0 and item.on_hand > overstock_threshold and item.on_hand >= 20:
                findings.append(
                    AnomalyFinding(
                        anomaly_type="OVERSTOCK",
                        severity="MEDIUM",
                        product_id=item.product_id,
                        sku=item.sku,
                        product_name=item.product_name,
                        warehouse_id=item.warehouse_id,
                        warehouse_name=item.warehouse_name,
                        metric_value=float(item.on_hand),
                        expected_value=round(float(overstock_threshold), 2),
                        description=(
                            f"Tồn kho ({item.on_hand}) vượt ngưỡng tồn mục tiêu ({round(overstock_threshold, 1)}) "
                            f"dựa trên nhu cầu {round(item.avg_daily_demand, 2)}/ngày."
                        ),
                        recommendation="Tạm ngưng nhập thêm; cân nhắc điều chuyển sang kho có nhu cầu cao hơn.",
                        detected_at=detected_at,
                    )
                )

    return findings


def detect_slow_moving_anomalies(req: AnomalyRequest, detected_at: str) -> list[AnomalyFinding]:
    findings: list[AnomalyFinding] = []
    for s in req.slow_moving_candidates:
        if s.on_hand > 0 and s.days_since_last_outbound >= req.slow_moving_days:
            severity = "HIGH" if s.days_since_last_outbound >= req.slow_moving_days * 2 else "MEDIUM"
            findings.append(
                AnomalyFinding(
                    anomaly_type="SLOW_MOVING",
                    severity=severity,
                    product_id=s.product_id,
                    sku=s.sku,
                    product_name=s.product_name,
                    warehouse_id=s.warehouse_id,
                    warehouse_name=s.warehouse_name,
                    metric_value=float(s.days_since_last_outbound),
                    expected_value=float(req.slow_moving_days),
                    description=(
                        f"{s.product_name} ({s.sku}) còn {s.on_hand} đơn vị tồn nhưng đã {s.days_since_last_outbound} "
                        f"ngày chưa phát sinh xuất kho."
                    ),
                    recommendation="Kiểm tra kế hoạch xả hàng, điều chuyển hoặc kiểm kê chất lượng tồn kho.",
                    detected_at=detected_at,
                )
            )
    return findings


def _extract_hour(ts: str) -> float:
    try:
        dt = datetime.fromisoformat(ts.replace("Z", "+00:00"))
        return float(dt.hour)
    except ValueError:
        return 12.0


def detect_movement_outliers(req: AnomalyRequest, detected_at: str) -> list[AnomalyFinding]:
    """
    Detect abnormal stock movements using per-(product_id, movement_type) normalized
    multi-dimensional IsolationForest (abs_qty, qty_ratio, hour_of_day) so high-volume
    wholesale SKUs don't mask or trigger false positives on low-volume SKUs.
    """
    findings: list[AnomalyFinding] = []
    if len(req.movements) < 5:
        return findings

    df = pd.DataFrame([m.model_dump() for m in req.movements])
    df["abs_qty"] = df["quantity"].abs().astype(float)
    df["hour"] = [_extract_hour(m.movement_at) for m in req.movements]
    df["orig_idx"] = np.arange(len(req.movements))

    # Group by (product_id, movement_type) when group has >= 5 records; otherwise fall back to movement_type
    grouped = df.groupby(["product_id", "movement_type"], sort=False)
    fallback_indices: list[int] = []

    def _run_group(sub: pd.DataFrame) -> None:
        qtys = sub["abs_qty"].to_numpy(dtype=float)
        mean_val = float(np.mean(qtys))
        std_val = float(np.std(qtys))
        safe_mean = max(mean_val, 1e-6)
        ratios = qtys / safe_mean
        hours = sub["hour"].to_numpy(dtype=float) / 24.0
        features = np.column_stack([qtys, ratios, hours])

        iso = IsolationForest(contamination=0.15, random_state=42)
        preds = iso.fit_predict(features)

        threshold = mean_val + max(std_val, 1.0)
        for local_i, pred in enumerate(preds):
            orig_i = int(sub.iloc[local_i]["orig_idx"])
            row = req.movements[orig_i]
            qty = abs(float(row.quantity))
            if pred == -1 and qty > threshold:
                severity = "HIGH" if qty > mean_val + 2.0 * max(std_val, 1.0) else "MEDIUM"
                findings.append(
                    AnomalyFinding(
                        anomaly_type="ABNORMAL_MOVEMENT",
                        severity=severity,
                        product_id=row.product_id,
                        sku=row.sku,
                        product_name=row.product_name,
                        warehouse_id=row.warehouse_id,
                        warehouse_name=row.warehouse_name,
                        metric_value=round(qty, 3),
                        expected_value=round(mean_val, 2),
                        description=(
                            f"Giao dịch {row.movement_type} của {row.sku} có số lượng đột biến ({qty}) "
                            f"so với trung bình nhóm ({round(mean_val, 2)}, gấp {round(qty / safe_mean, 1)}x) lúc {row.movement_at}."
                        ),
                        recommendation="Đối chiếu chứng từ nhập/xuất hoặc kiểm tra sai sót nhập liệu số lượng.",
                        detected_at=detected_at,
                    )
                )

    for _, sub in grouped:
        if len(sub) >= 5:
            _run_group(sub)
        else:
            fallback_indices.extend(sub["orig_idx"].tolist())

    if len(fallback_indices) >= 5:
        _run_group(df.iloc[fallback_indices])

    return findings


def detect_demand_anomalies(req: AnomalyRequest, detected_at: str) -> list[AnomalyFinding]:
    findings: list[AnomalyFinding] = []
    for ds in req.demand_series:
        arr = np.asarray(ds.daily_quantities, dtype=float)
        if len(arr) < 10:
            continue
        baseline = arr[:-3]
        recent_avg = float(np.mean(arr[-3:]))
        base_mean = float(np.mean(baseline))
        base_std = float(np.std(baseline))
        if base_std < 1e-6:
            if base_mean > 0 and recent_avg > base_mean * 2.5:
                z_score = 3.0
            else:
                continue
        else:
            z_score = (recent_avg - base_mean) / base_std

        if abs(z_score) >= 2.5:
            direction = "tăng đột biến" if z_score > 0 else "giảm mạnh"
            findings.append(
                AnomalyFinding(
                    anomaly_type="DEMAND_ANOMALY",
                    severity="HIGH" if abs(z_score) >= 3.5 else "MEDIUM",
                    product_id=ds.product_id,
                    sku=ds.sku,
                    product_name=ds.product_name,
                    warehouse_id=ds.warehouse_id,
                    warehouse_name=ds.warehouse_name,
                    metric_value=round(recent_avg, 2),
                    expected_value=round(base_mean, 2),
                    description=(
                        f"Nhu cầu xuất kho 3 ngày gần nhất ({round(recent_avg, 2)}/ngày) {direction} "
                        f"so với nền lịch sử ({round(base_mean, 2)}/ngày, Z-score={round(z_score, 2)})."
                    ),
                    recommendation=(
                        "Xem xét cập nhật dự báo và kế hoạch nhập hàng."
                        if z_score > 0
                        else "Rà soát nguy cơ tồn kho chậm luân chuyển hoặc mất đơn hàng."
                    ),
                    detected_at=detected_at,
                )
            )
    return findings
