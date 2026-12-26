from datetime import date as date_type

from pydantic import BaseModel, Field, field_validator


class DailyDemandPoint(BaseModel):
    date: str
    outbound_quantity: float = Field(ge=0)

    @field_validator("date")
    @classmethod
    def validate_iso_date(cls, value: str) -> str:
        try:
            date_type.fromisoformat(value[:10])
        except ValueError as exc:
            raise ValueError(f"Invalid ISO date format: {value!r} (expected YYYY-MM-DD)") from exc
        return value


class ForecastRequest(BaseModel):
    product_id: int
    sku: str
    product_name: str | None = None
    warehouse_id: int | None = None
    horizon_days: int = Field(default=7, ge=1, le=90)
    history: list[DailyDemandPoint] = Field(default_factory=list)
    category_avg_daily_demand: float | None = Field(default=None, ge=0)


class ForecastDayItem(BaseModel):
    day_index: int
    forecast_date: str | None = None
    predicted_quantity: float = Field(ge=0)
    lower_bound: float | None = Field(default=None, ge=0)
    upper_bound: float | None = Field(default=None, ge=0)


class ForecastEvaluationMetrics(BaseModel):
    holdout_days: int = 0
    mae: float | None = None
    rmse: float | None = None
    wape: float | None = None
    mape: float | None = None
    baseline_model: str = "moving_average"
    baseline_mae: float | None = None
    baseline_rmse: float | None = None
    candidates_evaluated: list[str] = Field(default_factory=list)


class ForecastResponse(BaseModel):
    product_id: int
    sku: str
    product_name: str | None = None
    warehouse_id: int | None = None
    horizon_days: int
    predicted_total_demand: float = Field(ge=0)
    daily_average_demand: float = Field(ge=0)
    confidence_score: float = Field(ge=0, le=1)
    method: str
    data_quality: str = "GOOD"
    warning: str | None = None
    generated_at: str
    evaluation_metrics: ForecastEvaluationMetrics | None = None
    history_series: list[DailyDemandPoint] = Field(default_factory=list)
    daily_forecast: list[ForecastDayItem]
