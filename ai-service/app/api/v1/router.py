from fastapi import APIRouter

from app.api.v1.analytics import router as analytics_router
from app.api.v1.health import router as health_router

api_v1_router = APIRouter(prefix="/api/v1")
api_v1_router.include_router(health_router)
api_v1_router.include_router(analytics_router)


@api_v1_router.get("/capabilities", tags=["Meta"])
def get_capabilities() -> dict:
    return {
        "service": "iscms-ai-service",
        "modules": ["forecasting", "reorder-recommendation", "anomaly-detection", "ai-assistant"],
        "db_write_access": False,
    }
