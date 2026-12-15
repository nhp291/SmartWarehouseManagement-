from fastapi.testclient import TestClient

from app.core.config import get_settings
from app.main import app

client = TestClient(app)


def test_internal_endpoints_require_key_when_configured(monkeypatch):
    monkeypatch.setenv("AI_INTERNAL_API_KEY", "super-secret-internal-key")
    monkeypatch.setenv("AI_REQUIRE_INTERNAL_AUTH", "true")
    get_settings.cache_clear()

    try:
        # Missing key -> 401
        res_missing = client.post(
            "/internal/v1/forecast",
            json={"product_id": 1, "sku": "SKU-1", "horizon_days": 7, "history": []},
        )
        assert res_missing.status_code == 401

        # Wrong key -> 401
        res_wrong = client.post(
            "/internal/v1/forecast",
            headers={"X-Internal-API-Key": "wrong-key"},
            json={"product_id": 1, "sku": "SKU-1", "horizon_days": 7, "history": []},
        )
        assert res_wrong.status_code == 401

        # Valid key -> 200
        res_ok = client.post(
            "/internal/v1/forecast",
            headers={"X-Internal-API-Key": "super-secret-internal-key"},
            json={"product_id": 1, "sku": "SKU-1", "horizon_days": 7, "history": []},
        )
        assert res_ok.status_code == 200
        # Health stays accessible
        assert client.get("/health").status_code == 200
    finally:
        get_settings.cache_clear()
