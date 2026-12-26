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
from app.schemas.intelligence import (
    AbcXyzRequest,
    AbcXyzResponse,
    ExecutiveBriefingRequest,
    ExecutiveBriefingResponse,
    ExpiryRiskRequest,
    ExpiryRiskResponse,
    RebalancingRequest,
    RebalancingResponse,
    ReceiptOcrRequest,
    ReceiptOcrResponse,
    ShrinkageAuditRequest,
    ShrinkageAuditResponse,
    SupplierScorecardRequest,
    SupplierScorecardResponse,
    WhatIfRequest,
    WhatIfResponse,
)
from app.services.anomaly_service import detect_anomalies
from app.services.chat_service import answer_assistant
from app.services.forecast_service import compute_forecast
from app.services.intelligence_service import (
    analyze_expiry_risk,
    analyze_shrinkage,
    compute_abc_xyz,
    compute_rebalancing_suggestions,
    compute_supplier_scorecard,
    generate_executive_briefing,
    parse_receipt_document,
    simulate_what_if,
)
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


@internal_v1_router.post("/expiry-risk", response_model=ExpiryRiskResponse)
def internal_expiry_risk(request: ExpiryRiskRequest) -> ExpiryRiskResponse:
    return analyze_expiry_risk(request)


@internal_v1_router.post("/rebalancing", response_model=RebalancingResponse)
def internal_rebalancing(request: RebalancingRequest) -> RebalancingResponse:
    return compute_rebalancing_suggestions(request)


@internal_v1_router.post("/supplier-scorecard", response_model=SupplierScorecardResponse)
def internal_supplier_scorecard(request: SupplierScorecardRequest) -> SupplierScorecardResponse:
    return compute_supplier_scorecard(request)


@internal_v1_router.post("/abc-xyz", response_model=AbcXyzResponse)
def internal_abc_xyz(request: AbcXyzRequest) -> AbcXyzResponse:
    return compute_abc_xyz(request)


@internal_v1_router.post("/what-if", response_model=WhatIfResponse)
def internal_what_if(request: WhatIfRequest) -> WhatIfResponse:
    return simulate_what_if(request)


@internal_v1_router.post("/shrinkage-audit", response_model=ShrinkageAuditResponse)
def internal_shrinkage_audit(request: ShrinkageAuditRequest) -> ShrinkageAuditResponse:
    return analyze_shrinkage(request)


@internal_v1_router.post("/briefing", response_model=ExecutiveBriefingResponse)
def internal_briefing(request: ExecutiveBriefingRequest) -> ExecutiveBriefingResponse:
    return generate_executive_briefing(request)


@internal_v1_router.post("/ocr-receipt", response_model=ReceiptOcrResponse)
def internal_ocr_receipt(request: ReceiptOcrRequest) -> ReceiptOcrResponse:
    return parse_receipt_document(request)
