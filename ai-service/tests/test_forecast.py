from datetime import date, timedelta
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_forecast_empty_and_low_history_handled_honestly():
    res_empty = client.post(
        "/internal/v1/forecast",
        json={"product_id": 1, "sku": "SKU-NEW", "horizon_days": 7, "history": []},
    )
    assert res_empty.status_code == 200
    data_empty = res_empty.json()
    assert data_empty["data_quality"] == "NO_HISTORY"
    assert data_empty["evaluation_metrics"] is None
    assert data_empty["predicted_total_demand"] == 0.0
    assert len(data_empty["daily_forecast"]) == 7

    res_low = client.post(
        "/internal/v1/forecast",
        json={
            "product_id": 2,
            "sku": "SKU-FEW",
            "horizon_days": 14,
            "history": [
                {"date": "2026-12-01", "outbound_quantity": 5},
                {"date": "2026-12-03", "outbound_quantity": 7},
            ],
        },
    )
    assert res_low.status_code == 200
    data_low = res_low.json()
    assert data_low["data_quality"] == "LOW_HISTORY"
    assert data_low["evaluation_metrics"] is None
    assert all(d["predicted_quantity"] >= 0 for d in data_low["daily_forecast"])


def test_forecast_gap_filling_model_selection_and_temporal_metrics():
    start = date(2026, 11, 1)
    history = []
    # 25 days with missing gaps (zero-sale days) and steady demand
    for i in range(25):
        if i % 4 == 0:
            continue  # intentional sparse gap to test continuous calendar filling
        history.append({"date": (start + timedelta(days=i)).isoformat(), "outbound_quantity": float(10 + (i % 5))})

    res = client.post(
        "/internal/v1/forecast",
        json={"product_id": 3, "sku": "SKU-STD", "product_name": "Standard SKU", "horizon_days": 30, "history": history},
    )
    assert res.status_code == 200
    data = res.json()
    assert data["horizon_days"] == 30
    assert data["data_quality"] == "GOOD"
    assert len(data["daily_forecast"]) == 30
    assert all(d["predicted_quantity"] >= 0 for d in data["daily_forecast"])
    metrics = data["evaluation_metrics"]
    assert metrics is not None
    assert metrics["holdout_days"] > 0
    assert metrics["mae"] is not None
    assert metrics["rmse"] is not None
    assert "moving_average_baseline" in metrics["candidates_evaluated"]


def test_forecast_invalid_horizon_rejected():
    res = client.post(
        "/internal/v1/forecast",
        json={"product_id": 1, "sku": "SKU-1", "horizon_days": -5, "history": []},
    )
    assert res.status_code == 422
