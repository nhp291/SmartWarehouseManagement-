from pydantic import BaseModel, Field


class DailyDemandPoint(BaseModel):
    date: str
    outbound_quantity: float = Field(ge=0)


class ForecastRequest(BaseModel):
    product_id: int
    sku: str
    warehouse_id: int | None = None
    horizon_days: int = Field(default=7, pattern=None)
    history: list[DailyDemandPoint] = Field(default_factory=list)


class ForecastDayItem(BaseModel):
    day_index: int
    predicted_quantity: float


class ForecastResponse(BaseModel):
    product_id: int
    sku: str
    warehouse_id: int | None = None
    horizon_days: int
    predicted_total_demand: float
    daily_average_demand: float
    confidence_score: float
    method: str
    daily_forecast: list[ForecastDayItem]


class ReorderCandidateInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    available_quantity: float
    min_stock_level: float = Field(ge=0)
    lead_time_days: int = Field(default=5, ge=1)
    avg_daily_demand: float = Field(ge=0)
    preferred_supplier_id: int | None = None
    preferred_supplier_name: str | None = None


class ReorderRequest(BaseModel):
    candidates: list[ReorderCandidateInput] = Field(default_factory=list)


class ReorderRecommendationItem(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    available_quantity: float
    reorder_point: float
    days_of_supply: float | None
    recommended_order_quantity: float
    urgency: str
    suggested_supplier_id: int | None = None
    suggested_supplier_name: str | None = None
    rationale: str


class ReorderResponse(BaseModel):
    recommendations: list[ReorderRecommendationItem]


class MovementInput(BaseModel):
    movement_id: int
    product_id: int
    sku: str
    warehouse_id: int
    movement_type: str
    quantity: float
    movement_at: str


class SlowMovingInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    on_hand: float
    days_since_last_outbound: int


class AnomalyRequest(BaseModel):
    movements: list[MovementInput] = Field(default_factory=list)
    slow_moving_candidates: list[SlowMovingInput] = Field(default_factory=list)


class AnomalyFinding(BaseModel):
    anomaly_type: str
    severity: str
    product_id: int
    sku: str
    warehouse_id: int
    metric_value: float
    description: str


class AnomalyResponse(BaseModel):
    anomalies: list[AnomalyFinding]


class AssistantRequest(BaseModel):
    question: str = Field(min_length=1, max_length=1000)
    allowed_scopes: list[str] = Field(default_factory=list)
    denied_scopes: list[str] = Field(default_factory=list)
    inventory_summary: dict = Field(default_factory=dict)
    purchase_summary: dict = Field(default_factory=dict)
    sales_summary: dict = Field(default_factory=dict)
    report_summary: dict = Field(default_factory=dict)


class AssistantResponse(BaseModel):
    answer: str
    used_scopes: list[str]
    denied_scopes: list[str]
    suggestions: list[str]
