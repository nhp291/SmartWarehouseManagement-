from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_reorder_avoids_duplicate_when_incoming_po_covers_demand():
    res = client.post(
        "/internal/v1/reorder",
        json={
            "candidates": [
                {
                    "product_id": 1,
                    "sku": "SKU-COVERED",
                    "product_name": "Covered by Incoming PO",
                    "warehouse_id": 1,
                    "current_stock": 5,
                    "available_quantity": 5,
                    "incoming_quantity": 80,
                    "min_stock_level": 10,
                    "lead_time_days": 5,
                    "avg_daily_demand": 2,
                },
                {
                    "product_id": 2,
                    "sku": "SKU-SHORT",
                    "product_name": "Urgent Shortfall",
                    "warehouse_id": 1,
                    "current_stock": 0,
                    "available_quantity": 0,
                    "incoming_quantity": 0,
                    "min_stock_level": 10,
                    "lead_time_days": 5,
                    "avg_daily_demand": 4,
                    "preferred_supplier_id": 10,
                    "preferred_supplier_name": "Alpha Supply",
                },
                {
                    "product_id": 3,
                    "sku": "SKU-NO-SIGNAL",
                    "product_name": "No demand no min stock",
                    "warehouse_id": 1,
                    "current_stock": 2,
                    "available_quantity": 2,
                    "incoming_quantity": 0,
                    "min_stock_level": 0,
                    "avg_daily_demand": 0,
                },
            ]
        },
    )
    assert res.status_code == 200
    data = res.json()
    assert data["skipped_covered_by_incoming"] == 1
    recs = data["recommendations"]
    assert len(recs) == 1
    assert recs[0]["sku"] == "SKU-SHORT"
    assert recs[0]["urgency"] == "CRITICAL"
    assert recs[0]["recommended_order_quantity"] > 0
    assert recs[0]["suggested_supplier_name"] == "Alpha Supply"
