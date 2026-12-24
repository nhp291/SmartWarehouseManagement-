import math
import numpy as np


def compute_regression_metrics(
    y_true: np.ndarray,
    y_pred: np.ndarray,
) -> dict[str, float | None]:
    """Compute time-ordered holdout error metrics without fabricating zero-denominator MAPE."""
    if len(y_true) == 0 or len(y_true) != len(y_pred):
        return {"mae": None, "rmse": None, "wape": None, "mape": None}

    y_t = np.asarray(y_true, dtype=float)
    y_p = np.asarray(y_pred, dtype=float)
    errors = np.abs(y_t - y_p)

    mae = float(np.mean(errors))
    rmse = float(np.sqrt(np.mean((y_t - y_p) ** 2)))

    total_actual = float(np.sum(np.abs(y_t)))
    wape = round(float(np.sum(errors) / total_actual), 4) if total_actual > 1e-9 else None

    nonzero_mask = np.abs(y_t) > 1e-6
    if np.any(nonzero_mask):
        mape = round(float(np.mean(errors[nonzero_mask] / np.abs(y_t[nonzero_mask]))), 4)
    else:
        mape = None

    return {
        "mae": None if math.isnan(mae) else round(mae, 4),
        "rmse": None if math.isnan(rmse) else round(rmse, 4),
        "wape": wape,
        "mape": mape,
    }
