"""Tests for upgraded ML models, supply chain intelligence engines, OCR, and actionable Copilot."""

from datetime import date, timedelta
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)
HEADERS = {"X-Internal-API-Key": "change-this-internal-ai-service-key"}


def test_forecast_cold_start_and_croston():
    resp = client.post(
        "/internal/v1/forecast",
        headers=HEADERS,
        json={
            "product_id": 101,
            "sku": "NEW-SKU-01",
            "product_name": "New Product",
            "horizon_days": 7,
            "history": [],
            "category_avg_daily_demand": 4.5,
        },
    )
    assert resp.status_code == 200
    data = resp.json()
    assert data["method"] == "category-cold-start"
    assert data["data_quality"] == "COLD_START"
    assert data["predicted_total_demand"] == 31.5

    start = date.today() - timedelta(days=25)
    history = [
        {"date": (start + timedelta(days=i)).isoformat(), "outbound_quantity": 10.0 if i % 4 == 0 else 0.0}
        for i in range(25)
    ]

    resp2 = client.post(
        "/internal/v1/forecast",
        headers=HEADERS,
        json={"product_id": 102, "sku": "SPARSE-01", "horizon_days": 7, "history": history},
    )
    assert resp2.status_code == 200
    metrics = resp2.json()["evaluation_metrics"]
    assert "croston_sba_intermittent" in metrics["candidates_evaluated"]
    assert "holt_damped_trend" in metrics["candidates_evaluated"]


def test_dynamic_safety_stock_and_eoq_reorder():
    resp = client.post(
        "/internal/v1/reorder",
        headers=HEADERS,
        json={
            "review_period_days": 14,
            "candidates": [
                {
                    "product_id": 1,
                    "sku": "SKU-DYN",
                    "product_name": "Dynamic Item",
                    "warehouse_id": 1,
                    "warehouse_name": "Kho HCM",
                    "available_quantity": 10,
                    "incoming_quantity": 0,
                    "min_stock_level": 5,
                    "lead_time_days": 7,
                    "lead_time_std_dev": 2.0,
                    "avg_daily_demand": 5.0,
                    "demand_std_dev": 2.5,
                    "service_level": 0.95,
                    "unit_cost": 50000,
                    "order_multiple": 10,
                }
            ],
        },
    )
    assert resp.status_code == 200
    items = resp.json()["recommendations"]
    assert len(items) == 1
    assert items[0]["safety_stock_method"] == "DYNAMIC_STATISTICAL"
    assert items[0]["safety_stock"] > 5
    assert items[0]["eoq_quantity"] is not None
    assert items[0]["recommended_order_quantity"] % 10 == 0


def test_expiry_risk_endpoint():
    resp = client.post(
        "/internal/v1/expiry-risk",
        headers=HEADERS,
        json={
            "horizon_days": 60,
            "lots": [
                {
                    "product_id": 1,
                    "sku": "MILK-01",
                    "product_name": "Sữa tươi",
                    "warehouse_id": 1,
                    "warehouse_name": "Kho HCM",
                    "lot_number": "LOT-2026A",
                    "expiry_date": "2027-01-05",
                    "days_until_expiry": 10,
                    "quantity_on_hand": 100,
                    "avg_daily_demand": 2.0,
                    "unit_cost": 25000,
                }
            ],
        },
    )
    assert resp.status_code == 200
    body = resp.json()
    assert len(body["items"]) == 1
    assert body["items"][0]["at_risk_quantity"] == 80.0
    assert body["items"][0]["risk_level"] == "CRITICAL"
    assert body["total_estimated_loss_value"] == 2000000.0


def test_rebalancing_endpoint():
    resp = client.post(
        "/internal/v1/rebalancing",
        headers=HEADERS,
        json={
            "nodes": [
                {
                    "product_id": 10,
                    "sku": "SKU-BAL",
                    "product_name": "Sản phẩm cân bằng",
                    "warehouse_id": 1,
                    "warehouse_name": "Kho HN",
                    "available_quantity": 500,
                    "min_stock_level": 20,
                    "avg_daily_demand": 2.0,
                },
                {
                    "product_id": 10,
                    "sku": "SKU-BAL",
                    "product_name": "Sản phẩm cân bằng",
                    "warehouse_id": 2,
                    "warehouse_name": "Kho HCM",
                    "available_quantity": 5,
                    "min_stock_level": 30,
                    "avg_daily_demand": 5.0,
                },
            ]
        },
    )
    assert resp.status_code == 200
    body = resp.json()
    assert len(body["suggestions"]) == 1
    assert body["suggestions"][0]["source_warehouse_id"] == 1
    assert body["suggestions"][0]["target_warehouse_id"] == 2
    assert body["suggestions"][0]["suggested_transfer_qty"] > 0


def test_supplier_scorecard_and_abc_xyz():
    resp = client.post(
        "/internal/v1/supplier-scorecard",
        headers=HEADERS,
        json={
            "suppliers": [
                {
                    "supplier_id": 1,
                    "supplier_code": "SUP-A",
                    "supplier_name": "NCC A",
                    "total_orders": 10,
                    "completed_orders": 10,
                    "on_time_orders": 9,
                    "total_ordered_qty": 1000,
                    "total_received_qty": 990,
                    "lead_times_days": [4.0, 5.0, 4.0, 5.0],
                    "price_variance_pct": 1.2,
                }
            ]
        },
    )
    assert resp.status_code == 200
    assert resp.json()["suppliers"][0]["tier"] == "A"

    resp_abc = client.post(
        "/internal/v1/abc-xyz",
        headers=HEADERS,
        json={
            "items": [
                {
                    "product_id": 1,
                    "sku": "SKU-A",
                    "product_name": "High Value",
                    "annual_consumption_value": 100000000,
                    "daily_demands": [10, 11, 9, 10, 10, 11],
                },
                {
                    "product_id": 2,
                    "sku": "SKU-C",
                    "product_name": "Low Value",
                    "annual_consumption_value": 5000000,
                    "daily_demands": [0, 0, 5, 0, 0, 12],
                },
            ]
        },
    )
    assert resp_abc.status_code == 200
    abc_items = resp_abc.json()["items"]
    assert abc_items[0]["segment"] == "AX"
    assert abc_items[0]["cycle_count_frequency"] == "WEEKLY"


def test_what_if_shrinkage_briefing_and_ocr():
    resp_wi = client.post(
        "/internal/v1/what-if",
        headers=HEADERS,
        json={
            "demand_multiplier": 1.5,
            "lead_time_delta_days": 5,
            "horizon_days": 30,
            "items": [
                {
                    "product_id": 1,
                    "sku": "SKU-WI",
                    "product_name": "Stress Item",
                    "warehouse_id": 1,
                    "warehouse_name": "Kho HCM",
                    "available_quantity": 20,
                    "incoming_quantity": 0,
                    "avg_daily_demand": 5.0,
                    "lead_time_days": 5,
                    "unit_cost": 10000,
                }
            ],
        },
    )
    assert resp_wi.status_code == 200
    assert resp_wi.json()["at_risk_sku_count"] == 1

    resp_sh = client.post(
        "/internal/v1/shrinkage-audit",
        headers=HEADERS,
        json={
            "events": [
                {
                    "event_type": "ADJUSTMENT",
                    "warehouse_id": 1,
                    "warehouse_name": "Kho HCM",
                    "product_id": 1,
                    "sku": "SKU-LOSS",
                    "product_name": "Loss Item",
                    "actor_username": "staff1",
                    "variance_quantity": -5,
                    "unit_cost": 100000,
                    "occurred_at": "2026-12-01T10:00:00Z",
                },
                {
                    "event_type": "STOCKTAKE_VARIANCE",
                    "warehouse_id": 1,
                    "warehouse_name": "Kho HCM",
                    "product_id": 1,
                    "sku": "SKU-LOSS",
                    "product_name": "Loss Item",
                    "actor_username": "staff1",
                    "variance_quantity": -8,
                    "unit_cost": 100000,
                    "occurred_at": "2026-12-10T10:00:00Z",
                },
            ]
        },
    )
    assert resp_sh.status_code == 200
    assert len(resp_sh.json()["findings"]) >= 1

    resp_br = client.post(
        "/internal/v1/briefing",
        headers=HEADERS,
        json={
            "username": "manager1",
            "roles": ["MANAGER"],
            "warehouse_scope_label": "Toàn hệ thống",
            "metrics": {"open_alerts": 4, "critical_alerts": 2, "low_stock_count": 3},
        },
    )
    assert resp_br.status_code == 200
    assert "manager1" in resp_br.json()["summary"]

    resp_ocr = client.post(
        "/internal/v1/ocr-receipt",
        headers=HEADERS,
        json={
            "po_number": "PO-2026-001",
            "raw_text": "SKU-001 | 50 | LOT-A1 | 2027-06-30\nSKU-002 | 15",
            "expected_lines": [
                {"product_id": 1, "sku": "SKU-001", "product_name": "Item 1", "remaining_quantity": 50},
                {"product_id": 2, "sku": "SKU-002", "product_name": "Item 2", "remaining_quantity": 20},
            ],
        },
    )
    assert resp_ocr.status_code == 200
    ocr = resp_ocr.json()
    assert ocr["discrepancy_count"] == 1
    assert ocr["lines"][0]["match_status"] == "MATCHED"
    assert ocr["lines"][1]["match_status"] == "QUANTITY_MISMATCH"


def test_copilot_returns_proposed_actions():
    resp = client.post(
        "/internal/v1/chat",
        headers=HEADERS,
        json={
            "question": "Sản phẩm nào sắp hết hàng cần đặt mua thêm?",
            "allowed_scopes": ["INVENTORY", "PURCHASE"],
            "denied_scopes": [],
            "inventory_summary": {"total_on_hand": 100, "low_stock_count": 2},
        },
    )
    assert resp.status_code == 200
    actions = resp.json()["proposed_actions"]
    assert any(a["action_type"] == "DRAFT_PO" for a in actions)
