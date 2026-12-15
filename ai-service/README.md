# ISCMS AI Service (Python 3.12+ / FastAPI)

Independent ML and LLM integration service for ISCMS (`db_write_access = False`). It never connects directly to MySQL and only processes scoped operational data sent by Spring Boot Backend.

## Architecture

- `app/core/`: Environment config (`Settings`) and constant-time internal header guard (`X-Internal-API-Key`).
- `app/api/internal_v1/`: Canonical internal endpoints consumed by Spring Boot (`/internal/v1/chat`, `/internal/v1/forecast`, `/internal/v1/reorder`, `/internal/v1/anomaly-detection`).
- `app/api/v1/`: Health endpoint (`/api/v1/health`, `/health`) and v1 compatibility routes.
- `app/ml/`: Continuous daily gap filling, outlier dampening, temporal holdout evaluation (`MAE`, `RMSE`, `WAPE`, `MAPE`), candidate model selection (`moving_average_baseline`, `weighted_moving_average`, `exponential_smoothing`, `ridge_trend_seasonal`), IsolationForest + Z-score anomaly detectors.
- `app/services/`: Grounded Vietnamese assistant (`chat_service.py` + `llm_client.py`), forecasting, smart reorder (net of incoming approved POs), and anomaly detection.

## Configuration

Copy `.env.example` to `.env`:
- `AI_INTERNAL_API_KEY`: Shared secret verified via `X-Internal-API-Key` header.
- `AI_REQUIRE_INTERNAL_AUTH`: Set `true` in production/Docker.
- `LLM_PROVIDER`: `none` (deterministic grounded Vietnamese responder), `openai`, `openai-compatible`, or `gemini`.
- `LLM_API_KEY` / `LLM_MODEL` / `LLM_BASE_URL`: Optional LLM credentials (never committed; Forecasting/Reorder/Anomalies run independently even if `LLM_API_KEY` is blank).

## Run & Test (Windows PowerShell)

```powershell
cd ai-service
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --port 8000
.\.venv\Scripts\python.exe -m pytest -v
```
