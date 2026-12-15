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
from app.services.analytics import (
    answer_assistant,
    compute_forecast,
    compute_reorder_recommendations,
    detect_anomalies,
)

router = APIRouter(tags=["AI Analytics"], dependencies=[Depends(verify_internal_api_key)])


@router.post("/forecast", response_model=ForecastResponse)
def forecast_demand(request: ForecastRequest) -> ForecastResponse:
    return compute_forecast(request)


@router.post("/reorder-recommendations", response_model=ReorderResponse)
def reorder_recommendations(request: ReorderRequest) -> ReorderResponse:
    return compute_reorder_recommendations(request)


@router.post("/anomalies", response_model=AnomalyResponse)
def anomaly_detection(request: AnomalyRequest) -> AnomalyResponse:
    return detect_anomalies(request)


@router.post("/assistant", response_model=AssistantResponse)
def ai_assistant(request: AssistantRequest) -> AssistantResponse:
    return answer_assistant(request)
