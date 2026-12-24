import pytest

from app.core.config import get_settings


@pytest.fixture(autouse=True)
def _isolate_test_settings(monkeypatch):
    """Ensure local .env internal auth settings do not break unit tests."""
    monkeypatch.setenv("AI_SERVICE_ENV", "test")
    monkeypatch.setenv("AI_REQUIRE_INTERNAL_AUTH", "false")
    monkeypatch.setenv("AI_INTERNAL_API_KEY", "")
    monkeypatch.setenv("LLM_PROVIDER", "none")
    monkeypatch.setenv("LLM_API_KEY", "")
    get_settings.cache_clear()
    yield
    get_settings.cache_clear()
