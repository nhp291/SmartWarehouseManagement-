# ISCMS AI Module API Contract (`/api/v1/ai`)

All endpoints require a valid JWT Bearer token and Spring Security RBAC authority. Frontend **must never** call FastAPI AI Service (`:8000`) directly.

## Endpoints

| Method | Path | Authority | Purpose |
|---|---|---|---|
| `GET` | `/api/v1/ai/overview` | `AI_FORECAST_READ` \| `AI_REORDER_READ` \| `AI_ANOMALY_READ` \| `AI_ASSISTANT_ASK` | Open alerts breakdown, reorder count, forecast count, recent alerts |
| `POST` | `/api/v1/ai/forecast/generate` (alias `/forecast`) | `AI_FORECAST_READ` | 7/14/30-day demand forecast with temporal holdout metrics |
| `POST` | `/api/v1/ai/reorder-recommendations/generate` (alias `/reorder-recommendations`) | `AI_REORDER_READ` | Net-position ROP reorder scan minus incoming approved PO quantities |
| `POST` | `/api/v1/ai/inventory-alerts/detect` (alias `/anomalies`) | `AI_ANOMALY_READ` | Detects & persists `OUT_OF_STOCK`, `LOW_STOCK`, `OVERSTOCK`, `SLOW_MOVING`, `ABNORMAL_MOVEMENT`, `DEMAND_ANOMALY` |
| `GET` | `/api/v1/ai/inventory-alerts` | `AI_ANOMALY_READ` | Paginated alert list filterable by `status`, `severity`, `alertType`, `warehouseId` |
| `PATCH` | `/api/v1/ai/inventory-alerts/{id}/status` | `AI_ALERT_MANAGE` | Transition alert status (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`, `DISMISSED`) |
| `POST` | `/api/v1/ai/chat` (alias `/assistant`) | `AI_ASSISTANT_ASK` | Grounded Vietnamese chat persisting user-owned conversation turns |
| `GET` | `/api/v1/ai/conversations` | `AI_ASSISTANT_ASK` | List caller's own conversations |
| `GET` | `/api/v1/ai/conversations/{id}/messages` | `AI_ASSISTANT_ASK` | Read owned conversation messages (`403` on other users) |
| `DELETE` | `/api/v1/ai/conversations/{id}` | `AI_ASSISTANT_ASK` | Delete owned conversation |
| `GET` | `/api/v1/ai/history` | `AI_FORECAST_READ` \| `AI_REORDER_READ` \| `AI_ANOMALY_READ` | Saved AI run history (`FORECAST`, `REORDER`, `ANOMALY`) |

## Security Invariants
- Backend filters all SQL context by user permissions (`INVENTORY_READ`, `PURCHASE_READ`, `SALES_READ`, `REPORT_READ`) and `WarehouseScopeService` before invoking FastAPI.
- AI recommendations are advisory only (`PO`/`SO` creation & inventory ledger updates always require authorized human workflows).
