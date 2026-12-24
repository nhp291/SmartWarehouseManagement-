from fastapi import APIRouter, Depends

from app.core.security import verify_internal_api_key
from app.schemas.ai import (
    AnomalyRequest,
    AnomalyResponse,
    AssistantRequest,
    AssistantResponse,
    ForecastRequest,
    ForecastResponse,
    ReorderRequest,
    ReorderResponse,
)
from app.services.anomaly_service import detect_anomalies
from app.services.chat_service import answer_assistant
from app.services.forecast_service import compute_forecast
from app.services.reorder_service import compute_reorder_recommendations

internal_v1_router = APIRouter(
    prefix="/internal/v1",
    tags=["Internal AI Service"],
    dependencies=[Depends(verify_internal_api_key)],
)


@internal_v1_router.post("/chat", response_model=AssistantResponse)
def internal_chat(request: AssistantRequest) -> AssistantResponse:
    return answer_assistant(request)


@internal_v1_router.post("/forecast", response_model=ForecastResponse)
def internal_forecast(request: ForecastRequest) -> ForecastResponse:
    return compute_forecast(request)


@internal_v1_router.post("/reorder", response_model=ReorderResponse)
def internal_reorder(request: ReorderRequest) -> ReorderResponse:
    return compute_reorder_recommendations(request)


@internal_v1_router.post("/anomaly-detection", response_model=AnomalyResponse)
def internal_anomaly_detection(request: AnomalyRequest) -> AnomalyResponse:
    return detect_anomalies(request)
