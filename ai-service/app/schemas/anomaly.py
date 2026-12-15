from pydantic import BaseModel, Field


class MovementInput(BaseModel):
    movement_id: int
    product_id: int
    sku: str
    product_name: str | None = None
    warehouse_id: int
    warehouse_name: str | None = None
    movement_type: str
    quantity: float
    movement_at: str


class SlowMovingInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str | None = None
    on_hand: float
    min_stock_level: float = 0.0
    avg_daily_demand: float = 0.0
    days_since_last_outbound: int


class StockStatusInput(BaseModel):
    product_id: int
    sku: str
    product_name: str
    warehouse_id: int
    warehouse_name: str | None = None
    on_hand: float = Field(ge=0)
    reserved: float = Field(default=0.0, ge=0)
    available: float = Field(ge=0)
    min_stock_level: float = Field(default=0.0, ge=0)
    avg_daily_demand: float = Field(default=0.0, ge=0)


class ProductDailyDemandInput(BaseModel):
    product_id: int
    sku: str
    product_name: str | None = None
    warehouse_id: int
    warehouse_name: str | None = None
    daily_quantities: list[float] = Field(default_factory=list)


class AnomalyRequest(BaseModel):
    movements: list[MovementInput] = Field(default_factory=list)
    slow_moving_candidates: list[SlowMovingInput] = Field(default_factory=list)
    stock_items: list[StockStatusInput] = Field(default_factory=list)
    demand_series: list[ProductDailyDemandInput] = Field(default_factory=list)
    slow_moving_days: int = Field(default=30, ge=1, le=365)
    overstock_days: int = Field(default=60, ge=14, le=365)


class AnomalyFinding(BaseModel):
    anomaly_type: str
    severity: str
    product_id: int
    sku: str
    product_name: str | None = None
    warehouse_id: int
    warehouse_name: str | None = None
    metric_value: float
    expected_value: float | None = None
    description: str
    recommendation: str | None = None
    detected_at: str


class AnomalyResponse(BaseModel):
    anomalies: list[AnomalyFinding]
    detected_at: str
