from pydantic import BaseModel, Field


class ReorderCandidateInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str | None = None
    unit_code: str | None = None
    current_stock: float | None = Field(default=None, ge=0)
    reserved_stock: float = Field(default=0.0, ge=0)
    available_quantity: float = Field(ge=0)
    incoming_quantity: float = Field(default=0.0, ge=0)
    min_stock_level: float = Field(ge=0)
    safety_stock: float | None = Field(default=None, ge=0)
    lead_time_days: int | None = Field(default=5, ge=1, le=180)
    lead_time_std_dev: float | None = Field(default=None, ge=0)
    avg_daily_demand: float = Field(ge=0)
    demand_std_dev: float | None = Field(default=None, ge=0)
    service_level: float = Field(default=0.95, ge=0.5, le=0.999)
    unit_cost: float | None = Field(default=None, ge=0)
    min_order_qty: float | None = Field(default=None, ge=0)
    order_multiple: float | None = Field(default=None, ge=1)
    forecast_demand: float | None = Field(default=None, ge=0)
    preferred_supplier_id: int | None = None
    preferred_supplier_name: str | None = None


class ReorderRequest(BaseModel):
    review_period_days: int = Field(default=14, ge=1, le=90)
    candidates: list[ReorderCandidateInput] = Field(default_factory=list)


class ReorderRecommendationItem(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str | None = None
    unit_code: str | None = None
    current_stock: float
    reserved_stock: float = 0.0
    available_quantity: float
    incoming_quantity: float = 0.0
    min_stock_level: float
    safety_stock: float
    forecast_demand: float = 0.0
    reorder_point: float
    days_of_supply: float | None = None
    recommended_order_quantity: float = Field(ge=0)
    urgency: str
    suggested_supplier_id: int | None = None
    suggested_supplier_name: str | None = None
    lead_time_days: int = 5
    safety_stock_method: str = "DYNAMIC_STATISTICAL"
    eoq_quantity: float | None = None
    rationale: str
    generated_at: str


class ReorderResponse(BaseModel):
    recommendations: list[ReorderRecommendationItem]
    skipped_covered_by_incoming: int = 0
    generated_at: str
