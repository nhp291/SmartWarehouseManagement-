from datetime import date, datetime, timedelta, timezone
import numpy as np

from app.ml.forecasting.models import (
    build_continuous_daily_series,
    dampen_outliers,
    select_best_model_and_forecast,
)
from app.schemas.forecast import (
    DailyDemandPoint,
    ForecastDayItem,
    ForecastEvaluationMetrics,
    ForecastRequest,
    ForecastResponse,
)
from app.utils.validation import safe_float


def compute_forecast(req: ForecastRequest) -> ForecastResponse:
    horizon = req.horizon_days if req.horizon_days in (7, 14, 30) else 7
    now_iso = datetime.now(timezone.utc).isoformat()

    if not req.history:
        start = date.today() + timedelta(days=1)
        cat_avg = safe_float(req.category_avg_daily_demand) if req.category_avg_daily_demand else 0.0
        if cat_avg > 0:
            margin = round(cat_avg * 0.35, 3)
            daily_cold = [
                ForecastDayItem(
                    day_index=i + 1,
                    forecast_date=(start + timedelta(days=i)).isoformat(),
                    predicted_quantity=round(cat_avg, 3),
                    lower_bound=round(max(0.0, cat_avg - margin), 3),
                    upper_bound=round(cat_avg + margin, 3),
                )
                for i in range(horizon)
            ]
            total_cold = round(cat_avg * horizon, 3)
            return ForecastResponse(
                product_id=req.product_id,
                sku=req.sku,
                product_name=req.product_name,
                warehouse_id=req.warehouse_id,
                horizon_days=horizon,
                predicted_total_demand=total_cold,
                daily_average_demand=round(cat_avg, 3),
                confidence_score=0.42,
                method="category-cold-start",
                data_quality="COLD_START",
                warning="Sản phẩm chưa có lịch sử xuất kho; dự báo tạm ước tính từ nhu cầu trung bình cùng danh mục (Cold-Start).",
                generated_at=now_iso,
                evaluation_metrics=None,
                history_series=[],
                daily_forecast=daily_cold,
            )

        daily_zero = [
            ForecastDayItem(
                day_index=i + 1,
                forecast_date=(start + timedelta(days=i)).isoformat(),
                predicted_quantity=0.0,
                lower_bound=0.0,
                upper_bound=0.0,
            )
            for i in range(horizon)
        ]
        return ForecastResponse(
            product_id=req.product_id,
            sku=req.sku,
            product_name=req.product_name,
            warehouse_id=req.warehouse_id,
            horizon_days=horizon,
            predicted_total_demand=0.0,
            daily_average_demand=0.0,
            confidence_score=0.25,
            method="zero-history-fallback",
            data_quality="NO_HISTORY",
            warning="Chưa có dữ liệu xuất bán hợp lệ cho sản phẩm trong phạm vi kho đã chọn.",
            generated_at=now_iso,
            evaluation_metrics=None,
            history_series=[],
            daily_forecast=daily_zero,
        )

    continuous_series, raw_history = build_continuous_daily_series(
        [p.model_dump() for p in req.history]
    )
    last_history_dt = continuous_series.index[-1]
    raw_y = continuous_series.to_numpy(dtype=float)
    cleaned_y, outlier_adjusted = dampen_outliers(raw_y)

    outcome = select_best_model_and_forecast(cleaned_y, horizon)
    preds = outcome["preds"]
    res_std = outcome["residual_std"]
    margin = 1.28 * res_std

    daily_items: list[ForecastDayItem] = []
    for i, val in enumerate(preds):
        pred_val = round(max(0.0, safe_float(float(val))), 3)
        f_date = (last_history_dt + timedelta(days=i + 1)).isoformat()
        lower = round(max(0.0, pred_val - margin), 3)
        upper = round(max(pred_val, pred_val + margin), 3)
        daily_items.append(
            ForecastDayItem(
                day_index=i + 1,
                forecast_date=f_date,
                predicted_quantity=pred_val,
                lower_bound=lower,
                upper_bound=upper,
            )
        )

    total_pred = round(sum(item.predicted_quantity for item in daily_items), 3)
    daily_avg = round(total_pred / horizon, 3)

    warning = outcome["warning"]
    if outlier_adjusted:
        note = "Đã tự động làm mượt giá trị đột biến bất thường trong chuỗi lịch sử để tránh lệch dự báo."
        warning = f"{warning} {note}".strip() if warning else note

    eval_metrics = (
        ForecastEvaluationMetrics(**outcome["metrics"])
        if outcome["metrics"] is not None
        else None
    )

    return ForecastResponse(
        product_id=req.product_id,
        sku=req.sku,
        product_name=req.product_name,
        warehouse_id=req.warehouse_id,
        horizon_days=horizon,
        predicted_total_demand=total_pred,
        daily_average_demand=daily_avg,
        confidence_score=outcome["confidence"],
        method=outcome["method"],
        data_quality=outcome["data_quality"],
        warning=warning,
        generated_at=now_iso,
        evaluation_metrics=eval_metrics,
        history_series=[DailyDemandPoint(**pt) for pt in raw_history[-30:]],
        daily_forecast=daily_items,
    )
