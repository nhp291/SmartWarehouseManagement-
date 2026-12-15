from datetime import date, timedelta
import numpy as np
import pandas as pd
from sklearn.linear_model import Ridge

from app.ml.evaluation.metrics import compute_regression_metrics


def build_continuous_daily_series(
    points: list[dict],
) -> tuple[pd.Series, list[dict]]:
    """Fill calendar gaps with 0.0 outbound demand and return clean continuous series."""
    if not points:
        return pd.Series(dtype=float), []

    df = pd.DataFrame(points)
    df["dt"] = pd.to_datetime(df["date"]).dt.date
    df["qty"] = pd.to_numeric(df["outbound_quantity"], errors="coerce").fillna(0.0).clip(lower=0.0)
    grouped = df.groupby("dt", as_index=True)["qty"].sum().sort_index()

    start_dt: date = grouped.index.min()
    end_dt: date = grouped.index.max()
    full_index = [start_dt + timedelta(days=i) for i in range((end_dt - start_dt).days + 1)]
    continuous = grouped.reindex(full_index, fill_value=0.0).astype(float)

    raw_series = [
        {"date": d.isoformat(), "outbound_quantity": round(float(val), 3)}
        for d, val in continuous.items()
    ]
    return continuous, raw_series


def dampen_outliers(y: np.ndarray) -> tuple[np.ndarray, bool]:
    """Dampen extreme demand spikes (> Q3 + 3*IQR) when history is large enough."""
    if len(y) < 7:
        return y.copy(), False
    q1, q3 = np.percentile(y, [25, 75])
    iqr = q3 - q1
    upper_cap = float(q3 + 3.0 * iqr) if iqr > 1e-6 else float(np.mean(y) + 3.5 * np.std(y))
    if upper_cap <= 0:
        return y.copy(), False
    clipped = np.minimum(y, max(upper_cap, float(np.median(y)) * 2.0 + 1.0))
    return clipped, bool(np.any(clipped < y - 1e-6))


def _forecast_moving_average(train: np.ndarray, horizon: int, window: int = 7) -> np.ndarray:
    tail = train[-min(window, len(train)):]
    val = max(0.0, float(np.mean(tail)))
    return np.full(horizon, val, dtype=float)


def _forecast_weighted_ma(train: np.ndarray, horizon: int, window: int = 7) -> np.ndarray:
    tail = train[-min(window, len(train)):]
    weights = np.arange(1, len(tail) + 1, dtype=float)
    val = max(0.0, float(np.dot(tail, weights) / np.sum(weights)))
    return np.full(horizon, val, dtype=float)


def _forecast_ses(train: np.ndarray, horizon: int, alpha: float) -> np.ndarray:
    level = float(train[0])
    for v in train[1:]:
        level = alpha * float(v) + (1.0 - alpha) * level
    return np.full(horizon, max(0.0, level), dtype=float)


def _forecast_ridge_trend(train: np.ndarray, horizon: int) -> np.ndarray:
    n = len(train)
    t = np.arange(n, dtype=float)
    # Trend + weekly seasonality encoding prevents naive unbounded extrapolation
    x_train = np.column_stack([
        t,
        np.sin(2.0 * np.pi * (t % 7.0) / 7.0),
        np.cos(2.0 * np.pi * (t % 7.0) / 7.0),
    ])
    model = Ridge(alpha=5.0)
    model.fit(x_train, train)

    ft = np.arange(n, n + horizon, dtype=float)
    x_future = np.column_stack([
        ft,
        np.sin(2.0 * np.pi * (ft % 7.0) / 7.0),
        np.cos(2.0 * np.pi * (ft % 7.0) / 7.0),
    ])
    raw_preds = model.predict(x_future)
    mean_anchor = float(np.mean(train[-min(14, n):]))
    # Anchor long-horizon linear drift toward recent window mean so distant points stay realistic
    blended = 0.6 * raw_preds + 0.4 * mean_anchor
    return np.maximum(0.0, blended)


def select_best_model_and_forecast(
    y: np.ndarray,
    horizon: int,
) -> dict:
    """
    Compare candidate forecasting models using chronological holdout evaluation (no future leakage),
    then refit the winning model on the full series.
    """
    n = len(y)
    if n < 7:
        preds = _forecast_moving_average(y, horizon, window=n)
        return {
            "preds": preds,
            "method": "simple-moving-average",
            "confidence": round(min(0.54, 0.36 + 0.03 * n), 2),
            "data_quality": "LOW_HISTORY",
            "warning": f"Chỉ có {n} ngày dữ liệu liên tục; chưa đủ dữ liệu kiểm chứng sai số (cần tối thiểu 7 ngày).",
            "metrics": None,
            "residual_std": float(np.std(y)) if n > 1 else max(0.5, float(np.mean(y)) * 0.25),
        }

    holdout = min(7, max(2, n // 4))
    train = y[:-holdout]
    test = y[-holdout:]

    candidates: dict[str, callable] = {
        "moving_average_baseline": lambda tr, h: _forecast_moving_average(tr, h, window=7),
        "weighted_moving_average": lambda tr, h: _forecast_weighted_ma(tr, h, window=7),
        "exponential_smoothing_0.35": lambda tr, h: _forecast_ses(tr, h, alpha=0.35),
        "exponential_smoothing_0.55": lambda tr, h: _forecast_ses(tr, h, alpha=0.55),
    }
    if len(train) >= 14:
        candidates["ridge_trend_seasonal"] = _forecast_ridge_trend

    baseline_pred = candidates["moving_average_baseline"](train, holdout)
    baseline_metrics = compute_regression_metrics(test, baseline_pred)

    best_name = "moving_average_baseline"
    best_metrics = baseline_metrics
    best_rmse = baseline_metrics["rmse"] if baseline_metrics["rmse"] is not None else float("inf")

    for name, fn in candidates.items():
        val_pred = fn(train, holdout)
        metrics = compute_regression_metrics(test, val_pred)
        rmse = metrics["rmse"] if metrics["rmse"] is not None else float("inf")
        if rmse < best_rmse - 1e-6:
            best_rmse = rmse
            best_name = name
            best_metrics = metrics

    final_preds = candidates[best_name](y, horizon)
    best_val_pred = candidates[best_name](train, holdout)
    residual_std = float(np.std(test - best_val_pred))

    wape = best_metrics.get("wape")
    if wape is not None:
        confidence = max(0.35, min(0.94, round(0.92 - 0.35 * min(wape, 1.5), 2)))
    else:
        confidence = round(min(0.75, 0.55 + 0.005 * n), 2)

    return {
        "preds": np.maximum(0.0, final_preds),
        "method": best_name,
        "confidence": confidence,
        "data_quality": "GOOD" if n >= 14 else "MODERATE",
        "warning": None,
        "metrics": {
            "holdout_days": holdout,
            **best_metrics,
            "baseline_model": "moving_average_baseline",
            "baseline_mae": baseline_metrics["mae"],
            "baseline_rmse": baseline_metrics["rmse"],
            "candidates_evaluated": list(candidates.keys()),
        },
        "residual_std": max(0.25, residual_std),
    }
