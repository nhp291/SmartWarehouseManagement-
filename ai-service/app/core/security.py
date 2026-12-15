import hmac
from fastapi import Header, HTTPException, status

from app.core.config import get_settings


def verify_internal_api_key(
    x_internal_api_key: str | None = Header(default=None, alias="X-Internal-API-Key"),
) -> None:
    """Enforce internal service authentication when an internal key is configured or required."""
    settings = get_settings()
    configured_key = settings.ai_internal_api_key.strip()

    if not configured_key:
        if settings.ai_require_internal_auth:
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Internal AI authentication is misconfigured",
            )
        return

    if not x_internal_api_key or not hmac.compare_digest(x_internal_api_key.strip(), configured_key):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid or missing internal service API key",
        )
