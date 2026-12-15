from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_anomaly_detection_all_categories():
    payload = {
        "movements": [
            {"movement_id": i, "product_id": 1, "sku": "SKU-M", "warehouse_id": 1, "movement_type": "OUTBOUND_ISSUE", "quantity": 5, "movement_at": "2026-12-01"}
            for i in range(1, 8)
        ] + [
            {"movement_id": 99, "product_id": 1, "sku": "SKU-M", "warehouse_id": 1, "movement_type": "OUTBOUND_ISSUE", "quantity": 450, "movement_at": "2026-12-08"}
        ],
        "slow_moving_candidates": [
            {"product_id": 2, "sku": "SKU-SLOW", "product_name": "Slow Item", "warehouse_id": 1, "on_hand": 30, "days_since_last_outbound": 45}
        ],
        "stock_items": [
            {"product_id": 3, "sku": "SKU-OOS", "product_name": "Out Stock", "warehouse_id": 1, "on_hand": 0, "reserved": 0, "available": 0, "min_stock_level": 5, "avg_daily_demand": 1.5},
            {"product_id": 4, "sku": "SKU-LOW", "product_name": "Low Stock", "warehouse_id": 1, "on_hand": 4, "reserved": 0, "available": 4, "min_stock_level": 10, "avg_daily_demand": 1.0},
            {"product_id": 5, "sku": "SKU-OVER", "product_name": "Over Stock", "warehouse_id": 1, "on_hand": 500, "reserved": 0, "available": 500, "min_stock_level": 10, "avg_daily_demand": 2.0},
        ],
        "demand_series": [
            {"product_id": 6, "sku": "SKU-SPIKE", "product_name": "Demand Spike", "warehouse_id": 1, "daily_quantities": [5, 4, 6, 5, 5, 4, 6, 5, 30, 32, 35]}
        ],
    }
    res = client.post("/internal/v1/anomaly-detection", json=payload)
    assert res.status_code == 200
    types = {f["anomaly_type"] for f in res.json()["anomalies"]}
    assert {"OUT_OF_STOCK", "LOW_STOCK", "OVERSTOCK", "SLOW_MOVING", "ABNORMAL_MOVEMENT", "DEMAND_ANOMALY"}.issubset(types)
