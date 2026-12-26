from typing import Any
from pydantic import BaseModel, Field


# =====================================================================
# 1. Expiry Risk & FEFO Optimization
# =====================================================================

class ExpiringLotInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str | None = None
    lot_number: str = ""
    expiry_date: str
    days_until_expiry: int
    quantity_on_hand: float = Field(ge=0)
    avg_daily_demand: float = Field(default=0.0, ge=0)
    unit_cost: float = Field(default=0.0, ge=0)


class ExpiryRiskRequest(BaseModel):
    lots: list[ExpiringLotInput] = Field(default_factory=list)
    horizon_days: int = Field(default=60, ge=7, le=365)


class ExpiryRiskItem(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str | None = None
    lot_number: str
    expiry_date: str
    days_until_expiry: int
    quantity_on_hand: float
    expected_consumption: float
    at_risk_quantity: float
    estimated_loss_value: float
    risk_level: str
    recommended_action: str
    rationale: str


class ExpiryRiskResponse(BaseModel):
    items: list[ExpiryRiskItem]
    total_at_risk_quantity: float
    total_estimated_loss_value: float
    generated_at: str


# =====================================================================
# 2. Inter-Warehouse Stock Rebalancing
# =====================================================================

class WarehouseStockNode(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str
    available_quantity: float = Field(ge=0)
    min_stock_level: float = Field(default=0.0, ge=0)
    avg_daily_demand: float = Field(default=0.0, ge=0)


class RebalancingRequest(BaseModel):
    nodes: list[WarehouseStockNode] = Field(default_factory=list)
    target_cover_days: int = Field(default=21, ge=7, le=120)
    excess_cover_days: int = Field(default=45, ge=14, le=365)


class RebalancingSuggestion(BaseModel):
    product_id: int
    sku: str
    product_name: str
    source_warehouse_id: int
    source_warehouse_name: str
    target_warehouse_id: int
    target_warehouse_name: str
    source_available: float
    target_available: float
    suggested_transfer_qty: float
    priority: str
    rationale: str


class RebalancingResponse(BaseModel):
    suggestions: list[RebalancingSuggestion]
    total_units_rebalanced: float
    generated_at: str


# =====================================================================
# 3. Supplier Scorecard & Lead-Time Prediction
# =====================================================================

class SupplierOrderMetricInput(BaseModel):
    supplier_id: int
    supplier_code: str
    supplier_name: str
    total_orders: int = Field(ge=0)
    completed_orders: int = Field(ge=0)
    on_time_orders: int = Field(ge=0)
    total_ordered_qty: float = Field(default=0.0, ge=0)
    total_received_qty: float = Field(default=0.0, ge=0)
    lead_times_days: list[float] = Field(default_factory=list)
    price_variance_pct: float = 0.0


class SupplierScorecardRequest(BaseModel):
    suppliers: list[SupplierOrderMetricInput] = Field(default_factory=list)


class SupplierScorecardItem(BaseModel):
    supplier_id: int
    supplier_code: str
    supplier_name: str
    total_orders: int
    otif_rate_pct: float
    fill_rate_pct: float
    predicted_lead_time_days: float
    lead_time_std_dev: float
    price_stability_score: float
    composite_score: float
    tier: str
    recommendation: str


class SupplierScorecardResponse(BaseModel):
    suppliers: list[SupplierScorecardItem]
    generated_at: str


# =====================================================================
# 4. ABC-XYZ Inventory Segmentation & Cycle Counting
# =====================================================================

class AbcXyzSkuInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    category_name: str | None = None
    annual_consumption_value: float = Field(ge=0)
    current_stock_value: float = Field(default=0.0, ge=0)
    daily_demands: list[float] = Field(default_factory=list)


class AbcXyzRequest(BaseModel):
    items: list[AbcXyzSkuInput] = Field(default_factory=list)


class AbcXyzItem(BaseModel):
    product_id: int
    sku: str
    product_name: str
    category_name: str | None = None
    annual_value: float
    value_share_pct: float
    cumulative_share_pct: float
    demand_cv: float
    abc_class: str
    xyz_class: str
    segment: str
    recommended_service_level: float
    cycle_count_frequency: str
    policy_note: str


class AbcXyzResponse(BaseModel):
    items: list[AbcXyzItem]
    segment_counts: dict[str, int]
    generated_at: str


# =====================================================================
# 5. Supply Chain What-If Simulator
# =====================================================================

class WhatIfSkuInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str
    available_quantity: float = Field(ge=0)
    incoming_quantity: float = Field(default=0.0, ge=0)
    avg_daily_demand: float = Field(ge=0)
    lead_time_days: int = Field(default=5, ge=1, le=180)
    unit_cost: float = Field(default=0.0, ge=0)


class WhatIfRequest(BaseModel):
    demand_multiplier: float = Field(default=1.3, ge=0.1, le=5.0)
    lead_time_delta_days: int = Field(default=5, ge=-30, le=90)
    horizon_days: int = Field(default=30, ge=7, le=180)
    items: list[WhatIfSkuInput] = Field(default_factory=list)


class WhatIfSkuImpact(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str
    baseline_days_of_supply: float | None
    simulated_days_of_supply: float | None
    will_stockout: bool
    additional_order_qty: float
    estimated_budget_impact: float
    risk_level: str


class WhatIfResponse(BaseModel):
    demand_multiplier: float
    lead_time_delta_days: int
    horizon_days: int
    at_risk_sku_count: int
    total_additional_units: float
    total_budget_impact: float
    impacts: list[WhatIfSkuImpact]
    summary: str
    generated_at: str


# =====================================================================
# 6. Audit & Shrinkage Intelligence
# =====================================================================

class ShrinkageEventInput(BaseModel):
    event_type: str  # ADJUSTMENT | STOCKTAKE_VARIANCE
    warehouse_id: int
    warehouse_name: str
    product_id: int
    sku: str
    product_name: str
    actor_username: str
    variance_quantity: float  # negative means loss/shrinkage
    unit_cost: float = Field(default=0.0, ge=0)
    reason: str | None = None
    occurred_at: str


class ShrinkageAuditRequest(BaseModel):
    events: list[ShrinkageEventInput] = Field(default_factory=list)


class ShrinkagePatternFinding(BaseModel):
    pattern_type: str  # REPEATED_SKU_LOSS | REPEATED_ACTOR_ADJUSTMENT | WAREHOUSE_SHRINKAGE_SPIKE
    severity: str
    warehouse_id: int | None = None
    warehouse_name: str | None = None
    sku: str | None = None
    actor_username: str | None = None
    occurrence_count: int
    total_loss_quantity: float
    estimated_loss_value: float
    description: str
    recommendation: str


class ShrinkageAuditResponse(BaseModel):
    findings: list[ShrinkagePatternFinding]
    total_loss_value: float
    generated_at: str


# =====================================================================
# 7. Role-Based Executive Briefing
# =====================================================================

class ExecutiveBriefingRequest(BaseModel):
    username: str
    roles: list[str] = Field(default_factory=list)
    warehouse_scope_label: str = "Toàn hệ thống"
    metrics: dict[str, Any] = Field(default_factory=dict)


class ExecutiveBriefingResponse(BaseModel):
    headline: str
    summary: str
    priority_bullets: list[str]
    llm_used: bool = False
    llm_provider: str = "deterministic-fallback"
    generated_at: str


# =====================================================================
# 8. AI OCR / Vision Receipt Verification
# =====================================================================

class ExpectedPoLineInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    remaining_quantity: float = Field(ge=0)


class ReceiptOcrRequest(BaseModel):
    image_base64: str | None = None
    mime_type: str = "image/jpeg"
    raw_text: str | None = None
    po_number: str | None = None
    expected_lines: list[ExpectedPoLineInput] = Field(default_factory=list)


class ExtractedReceiptLine(BaseModel):
    sku: str
    product_name: str | None = None
    extracted_quantity: float
    lot_number: str | None = None
    expiry_date: str | None = None
    expected_quantity: float | None = None
    matched_product_id: int | None = None
    match_status: str  # MATCHED | QUANTITY_MISMATCH | UNEXPECTED_SKU | MISSING_FROM_DOC


class ReceiptOcrResponse(BaseModel):
    po_number: str | None = None
    lines: list[ExtractedReceiptLine]
    discrepancy_count: int
    extraction_method: str
    notes: str
    generated_at: str
