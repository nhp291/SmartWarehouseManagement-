from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_forecast_7_14_30_days():
    payload = {
        "product_id": 1,
        "sku": "SKU-001",
        "horizon_days": 14,
        "history": [
            {"date": "2026-12-01", "outbound_quantity": 10},
            {"date": "2026-12-02", "outbound_quantity": 12},
            {"date": "2026-12-03", "outbound_quantity": 14},
            {"date": "2026-12-04", "outbound_quantity": 15},
        ],
    }
    res = client.post("/api/v1/forecast", json=payload)
    assert res.status_code == 200
    data = res.json()
    assert data["horizon_days"] == 14
    assert len(data["daily_forecast"]) == 14
    assert data["predicted_total_demand"] > 0


def test_reorder_recommendations():
    payload = {
        "candidates": [
            {
                "product_id": 1,
                "sku": "SKU-LOW",
                "product_name": "Low Item",
                "warehouse_id": 1,
                "available_quantity": 3,
                "min_stock_level": 10,
                "lead_time_days": 5,
                "avg_daily_demand": 4,
                "preferred_supplier_id": 2,
                "preferred_supplier_name": "Top Supplier",
            }
        ]
    }
    res = client.post("/api/v1/reorder-recommendations", json=payload)
    assert res.status_code == 200
    recs = res.json()["recommendations"]
    assert len(recs) == 1
    assert recs[0]["urgency"] == "HIGH"
    assert recs[0]["recommended_order_quantity"] > 0


def test_anomaly_detection():
    payload = {
        "movements": [
            {"movement_id": i, "product_id": 1, "sku": "SKU-1", "warehouse_id": 1, "movement_type": "OUTBOUND_ISSUE", "quantity": 5, "movement_at": "2026-12-01"}
            for i in range(1, 8)
        ] + [
            {"movement_id": 99, "product_id": 1, "sku": "SKU-1", "warehouse_id": 1, "movement_type": "OUTBOUND_ISSUE", "quantity": 500, "movement_at": "2026-12-08"}
        ],
        "slow_moving_candidates": [
            {"product_id": 2, "sku": "SKU-SLOW", "product_name": "Slow Item", "warehouse_id": 1, "on_hand": 25, "days_since_last_outbound": 45}
        ],
    }
    res = client.post("/api/v1/anomalies", json=payload)
    assert res.status_code == 200
    types = {a["anomaly_type"] for a in res.json()["anomalies"]}
    assert "ABNORMAL_MOVEMENT" in types
    assert "SLOW_MOVING" in types


def test_assistant_respects_denied_scopes():
    res = client.post("/api/v1/assistant", json={
        "question": "Show me inventory and purchase orders",
        "allowed_scopes": ["INVENTORY"],
        "denied_scopes": ["PURCHASE"],
        "inventory_summary": {"total_skus": 5, "low_stock_count": 1, "out_of_stock_count": 0, "total_value": 1000},
    })
    assert res.status_code == 200
    data = res.json()
    assert "PURCHASE" in data["denied_scopes"]
    assert "low-stock count=1" in data["answer"]
