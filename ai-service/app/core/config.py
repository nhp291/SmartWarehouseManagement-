from functools import lru_cache
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    ai_service_port: int = 8000
    ai_service_env: str = "development"
    ai_cors_allowed_origins: str = "http://localhost:8080,http://localhost:5173"

    # Service-to-service shared secret between Spring Boot Backend and FastAPI AI Service
    ai_internal_api_key: str = ""
    ai_require_internal_auth: bool = False

    # Optional external LLM configuration (OpenAI-compatible or Gemini; falls back safely when unset)
    llm_provider: str = "none"
    llm_api_key: str = ""
    llm_model: str = "gpt-4o-mini"
    llm_base_url: str = ""
    llm_timeout_seconds: float = 12.0
    llm_max_tokens: int = 700
    llm_max_input_chars: int = 1200

    # Quantitative ML defaults
    forecast_default_review_days: int = 14
    anomaly_default_z_threshold: float = 2.5
    anomaly_default_slow_moving_days: int = 30
    anomaly_default_overstock_days: int = 60

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    @property
    def cors_origins_list(self) -> list[str]:
        return [
            origin.strip()
            for origin in self.ai_cors_allowed_origins.split(",")
            if origin.strip()
        ]


@lru_cache
def get_settings() -> Settings:
    return Settings()
