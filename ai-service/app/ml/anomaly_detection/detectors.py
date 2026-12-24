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


def detect_movement_outliers(req: AnomalyRequest, detected_at: str) -> list[AnomalyFinding]:
    findings: list[AnomalyFinding] = []
    if len(req.movements) < 5:
        return findings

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
        threshold = mean_val + max(std_val, 1.0)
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
                        f"Giao dịch {row.movement_type} có số lượng đột biến ({qty}) so với mức trung bình "
                        f"lịch sử ({round(mean_val, 2)}) tại thời điểm {row.movement_at}."
                    ),
                    recommendation="Đối chiếu chứng từ nhập/xuất hoặc kiểm tra sai sót nhập liệu số lượng.",
                    detected_at=detected_at,
                )
            )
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
