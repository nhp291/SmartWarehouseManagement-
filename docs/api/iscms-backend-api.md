# ISCMS Backend API & Architecture Reference

> **Architecture**: Modular Monolith (Spring Boot 3.3.6 / Java 21 / MySQL 8) + Independent AI Service (Python 3.12 / FastAPI / Pandas / NumPy / scikit-learn)  
> **Base Path**: `/api/v1`  
> **Swagger UI** (`dev` profile): `http://localhost:8080/swagger-ui/index.html`  
> **OpenAPI Spec**: `http://localhost:8080/v3/api-docs` (`securityScheme`: `bearerAuth`, 123 paths / 161 operations)

---

## 1. Response Envelope, Pagination & Error Codes

### 1.1 Standard Response (`ApiResponse<T>`)

Every endpoint and security filter error (`401`/`403`) returns the same JSON envelope:

```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Operation completed",
  "data": {},
  "errors": [],
  "timestamp": "2026-12-13T09:49:30.480Z",
  "traceId": "bd0948cff55048c8"
}
```

### 1.2 Standard Pagination (`PageResponse<T>`)

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

### 1.3 Stable Error Codes (`ErrorCode`)

| HTTP Status | Code | Trigger |
|---|---|---|
| `400` | `ERR_VALIDATION` | Jakarta Bean Validation failures (populates `errors[]` with field/message) |
| `400` | `ERR_INVALID_REQUEST` | Malformed JSON / wrong parameter type |
| `401` | `ERR_UNAUTHORIZED` | Missing or unauthenticated request |
| `401` | `ERR_INVALID_CREDENTIALS` | Invalid login credentials (never leaks username existence) |
| `401` | `ERR_TOKEN_INVALID` | Expired, malformed, or revoked JWT / refresh token |
| `401` | `ERR_TOKEN_REUSE` | Refresh token reuse detected (revokes all user sessions) |
| `423` | `ERR_ACCOUNT_LOCKED` | Account locked (5 consecutive failures in 15m) or disabled |
| `403` | `ERR_FORBIDDEN` | Missing required RBAC permission or out-of-scope warehouse |
| `404` | `ERR_NOT_FOUND` | Requested entity not found |
| `409` | `ERR_CONFLICT` | Duplicate SKU, username, email, code, or referenced record deletion |
| `409` | `ERR_OPTIMISTIC_LOCK` | Concurrent `@Version` update conflict |
| `422` | `ERR_BUSINESS_RULE` | Maker-checker violation, invalid status transition, insufficient stock |
| `503` | `ERR_AI_UNAVAILABLE` | Python AI service unreachable or timed out |
| `500` | `ERR_INTERNAL` | Unhandled server error (stacktrace suppressed from API response) |

---

## 2. Database Schema Mapping (Flyway `V1`–`V10`, MySQL 8 InnoDB `utf8mb4`)

Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate` in all profiles (`dev`, `docker`, `prod`, `test`). Cross-module JPA `@Entity` relationships use scalar foreign key IDs (enforced by ArchUnit `ModularArchitectureTest`) while database referential integrity is enforced via SQL `FOREIGN KEY` constraints in Flyway migrations.

| Migration | Tables Created / Updated |
|---|---|
| `V1__init_auth_rbac_audit.sql` | `permissions`, `roles`, `role_permissions`, `users`, `user_roles`, `refresh_tokens`, `audit_logs` |
| `V2__seed_permissions_and_roles.sql` | Seeds initial auth/user/rbac permissions and roles |
| `V3__phase_b_auth_rbac_audit_extensions.sql` | Aligns exact 7 system roles (`ADMIN`, `MANAGER`, `WAREHOUSE_MANAGER`, `WAREHOUSE_STAFF`, `PURCHASING_STAFF`, `SALES_STAFF`, `INVENTORY_CLERK`), creates `password_reset_tokens`, adds session tracking columns on `refresh_tokens`, adds `module`/`old_value`/`new_value` on `audit_logs` |
| `V4__phase_c_masterdata_and_warehouse.sql` | `categories`, `units`, `products`, `suppliers`, `customers`, `warehouses`, `warehouse_locations`, `user_warehouses` + Master Data & Warehouse permissions |
| `V5__phase_d_inventory.sql` | `stock_balances`, `stock_movements` (append-only, idempotency unique key `(reference_type, reference_id, reference_line_id, movement_type)`) |
| `V6__phase_e_purchase_and_receipt.sql` | `purchase_orders`, `purchase_order_items`, `purchase_order_history`, `goods_receipts`, `goods_receipt_items` |
| `V7__phase_f_sales_and_issue.sql` | `sales_orders`, `sales_order_items`, `goods_issues`, `goods_issue_items` |
| `V8__phase_g_stocktake_adjustment_transfer.sql` | `stocktakes`, `stocktake_items`, `stock_adjustments`, `stock_adjustment_items`, `stock_transfers`, `stock_transfer_items` |
| `V9__phase_hi_reporting_notification_audit.sql` | `notifications` + Reporting / Notification / Audit permissions |
| `V10__phase_j_ai_integration.sql` | `ai_recommendations` + AI permissions (`AI_FORECAST_READ`, `AI_REORDER_READ`, `AI_ANOMALY_READ`, `AI_ASSISTANT_ASK`) |

---

## 3. Permission Matrix (7 System Roles)

| Module / Capability | ADMIN | MANAGER | WAREHOUSE_MANAGER | WAREHOUSE_STAFF | PURCHASING_STAFF | SALES_STAFF | INVENTORY_CLERK |
|---|---|---|---|---|---|---|---|
| Users / Roles / Permissions | Full | — | — | — | — | — | — |
| Master Data (`PRODUCT`, `CATEGORY`, `UNIT`) | Full | Read/Create/Update | Read | Read | Read | Read | Read |
| Suppliers | Full | Read/Create/Update | Read | — | Read/Create/Update | — | — |
| Customers | Full | Read/Create/Update | Read | — | — | Read/Create/Update | — |
| Warehouses & Scope | Full | Read/Manage/Scope | Read/Manage/Scope | Read | Read | Read | Read |
| Inventory (`INVENTORY_READ`) | Yes | Yes | Yes | Yes | Yes | Yes | Yes |
| Inventory Valuation (`INVENTORY_VALUATION_READ`) | Yes | Yes | Yes | — | — | — | — |
| Purchase Orders | Full | Read/Approve/Cancel | Read | Read | Read/Create/Submit/Cancel | — | — |
| Goods Receipts | Full | Read | Read/Create/Submit/Confirm/Cancel | Read/Create/Submit | Read | — | — |
| Sales Orders | Full | Read/Approve/Cancel | Read | Read | — | Read/Create/Submit/Cancel | — |
| Goods Issues | Full | Read | Read/Create/Submit/Confirm/Cancel | Read/Create/Submit | — | Read | — |
| Stocktake | Full | Read | Read (`STOCKTAKE_READ`) | Read/Manage | — | — | Read/Manage/Complete |
| Stock Adjustment | Full | Read/Approve | Read/Create/Confirm | Read | — | — | Read/Create |
| Stock Transfer | Full | Read/Approve/Cancel | Read/Create/Submit/Dispatch/Receive/Cancel | Read/Dispatch/Receive | — | — | Read |
| Dashboard & Reports | Read/Export | Read/Export | Read | — | — | — | Read |
| Notifications | Read/Manage | Read/Manage | Read/Manage | Read/Manage | Read/Manage | Read/Manage | Read/Manage |
| Audit Logs | Full (`AUDIT_READ`) | Operational (`AUDIT_READ_SCOPED`) | — | — | — | — | — |
| AI (`FORECAST`, `REORDER`, `ANOMALY`, `ASSISTANT`) | All 4 | All 4 | All 4 | — | Forecast, Reorder, Assistant | Forecast, Assistant | Anomaly, Assistant |

---

## 4. Complete API Endpoint Catalog (`/api/v1`)

### 4.1 Health & Infrastructure (Public / Authenticated)
- `GET /api/v1/health` — Backend liveness probe
- `GET /api/v1/health/ecosystem` — Backend + MySQL DB + FastAPI AI service health
- `GET /actuator/health` — Spring Boot Actuator health (public; all other `/actuator/**` require `ADMIN`)

### 4.2 Authentication & Self Profile (`/api/v1/auth`)
- `POST /api/v1/auth/login` — Public. Accepts `identifier` (username or email) & `password`. Locks account for 15m after 5 consecutive failures.
- `POST /api/v1/auth/refresh` — Public. Rotates refresh token; detects reuse and revokes all user sessions.
- `POST /api/v1/auth/forgot-password` — Public. Generates SHA-256 hashed 15-minute reset token (never leaks email existence; returns raw token in non-`prod` profiles only).
- `POST /api/v1/auth/reset-password` — Public. Consumes reset token and revokes active sessions.
- `POST /api/v1/auth/logout` — Revokes current refresh token.
- `POST /api/v1/auth/logout-all` — Revokes all active sessions for current user.
- `GET /api/v1/auth/me` — Current authenticated user profile.
- `PUT /api/v1/auth/me` — Update own full name / phone / email.
- `POST /api/v1/auth/change-password` — Change password with current password check.
- `GET /api/v1/auth/sessions` — List active sessions for current user.
- `DELETE /api/v1/auth/sessions/{sessionId}` — Revoke a specific active session.
- `GET /api/v1/auth/login-history` — Current user's login audit history.

### 4.3 User, Role & Permission Management (`/api/v1/users`, `/roles`, `/permissions`)
- `GET /api/v1/users`, `POST /api/v1/users`, `GET /api/v1/users/{id}`, `PUT /api/v1/users/{id}`
- `PATCH /api/v1/users/{id}/status` — Activate, deactivate, or lock (prevents self-lock & locking last `ADMIN`)
- `PUT /api/v1/users/{id}/roles` — Assign roles (prevents removing `ADMIN` from last admin)
- `POST /api/v1/users/{id}/reset-password`, `GET /api/v1/users/{id}/login-history`
- `GET /api/v1/roles`, `POST /api/v1/roles`, `GET /api/v1/roles/{id}`, `PUT /api/v1/roles/{id}`, `DELETE /api/v1/roles/{id}`, `PUT /api/v1/roles/{id}/permissions`
- `GET /api/v1/permissions` — Grouped by resource

### 4.4 Master Data (`/api/v1/products`, `/categories`, `/units`, `/suppliers`, `/customers`)
- Products: `GET /products`, `POST /products`, `GET /products/{id}`, `PUT /products/{id}`, `PATCH /products/{id}/status`, `DELETE /products/{id}`
- Categories: `GET /categories`, `POST /categories`, `GET /categories/{id}`, `PUT /categories/{id}`, `DELETE /categories/{id}`
- Units: `GET /units`, `POST /units`, `GET /units/{id}`, `PUT /units/{id}`, `DELETE /units/{id}`
- Suppliers: `GET /suppliers`, `POST /suppliers`, `GET /suppliers/{id}`, `PUT /suppliers/{id}`, `PATCH /suppliers/{id}/status`, `DELETE /suppliers/{id}`, `GET /suppliers/{supplierId}/purchase-orders`, `GET /suppliers/{supplierId}/goods-receipts`
- Customers: `GET /customers`, `POST /customers`, `GET /customers/{id}`, `PUT /customers/{id}`, `PATCH /customers/{id}/status`, `DELETE /customers/{id}`, `GET /customers/{customerId}/sales-orders`

### 4.5 Warehouse & User Scope (`/api/v1/warehouses`)
- `GET /warehouses`, `POST /warehouses`, `GET /warehouses/{id}`, `PUT /warehouses/{id}`, `PATCH /warehouses/{id}/status`, `DELETE /warehouses/{id}`
- Locations: `GET /warehouses/{id}/locations`, `POST /warehouses/{id}/locations`, `PUT /warehouses/{warehouseId}/locations/{locationId}`, `DELETE /warehouses/{warehouseId}/locations/{locationId}`
- Scope Assignment: `GET /warehouses/my-scopes`, `GET /warehouses/{id}/users`, `PUT /warehouses/{id}/users`

### 4.6 Inventory (`/api/v1/inventory`) — Read-Only Queries (Mutations Only via Transactional Service)
- `GET /api/v1/inventory` — Aggregated product balances across accessible warehouses
- `GET /api/v1/inventory/balances` — Paginated balances by warehouse, location, lot, low-stock / out-of-stock filter
- `GET /api/v1/inventory/products/{productId}`, `GET /api/v1/inventory/warehouses/{warehouseId}`
- `GET /api/v1/inventory/availability` — Real-time available (`onHand - reserved`), on-hand, reserved, in-transit
- `GET /api/v1/inventory/valuation` — Inventory financial valuation (`INVENTORY_VALUATION_READ`)
- `GET /api/v1/inventory/expiring` — Expiring lots within N days
- `GET /api/v1/inventory/movements` — Immutable stock movement ledger

### 4.7 Purchase Orders & Goods Receipts (`/api/v1/purchases`, `/api/v1/receipts`)
- `GET /purchases`, `POST /purchases`, `GET /purchases/{id}`, `PUT /purchases/{id}`, `DELETE /purchases/{id}` (DRAFT only)
- `POST /purchases/{id}/submit`, `POST /purchases/{id}/approve` (maker-checker), `POST /purchases/{id}/reject` (maker-checker), `POST /purchases/{id}/cancel`, `GET /purchases/{id}/history`
- `GET /receipts`, `POST /receipts` (from APPROVED / PARTIALLY_RECEIVED PO), `GET /receipts/{id}`, `POST /receipts/{id}/submit`, `POST /receipts/{id}/confirm` (atomic inbound `InventoryTransactionService`), `POST /receipts/{id}/cancel`

### 4.8 Sales Orders & Goods Issues (`/api/v1/sales`, `/api/v1/issues`)
- `GET /sales`, `POST /sales`, `GET /sales/{id}`, `PUT /sales/{id}`, `DELETE /sales/{id}` (DRAFT only)
- `POST /sales/{id}/submit` (verifies availability), `POST /sales/{id}/approve` (maker-checker + locks & reserves stock), `POST /sales/{id}/reject`, `POST /sales/{id}/cancel` (releases reservation), `POST /sales/{id}/complete`
- `GET /issues`, `POST /issues` (from APPROVED SO), `GET /issues/{id}`, `POST /issues/{id}/submit`, `POST /issues/{id}/confirm` (consumes reservation + deducts stock atomically), `POST /issues/{id}/deliver`, `POST /issues/{id}/cancel`

### 4.9 Stocktake, Stock Adjustment & Stock Transfer (`/api/v1/stocktakes`, `/adjustments`, `/transfers`)
- Stocktakes: `GET /stocktakes`, `POST /stocktakes`, `GET /stocktakes/{id}`, `POST /stocktakes/{id}/start`, `POST /stocktakes/{id}/counts`, `POST /stocktakes/{id}/complete`, `POST /stocktakes/{id}/request-adjustment`, `POST /stocktakes/{id}/cancel`
- Adjustments: `GET /adjustments`, `POST /adjustments`, `GET /adjustments/{id}`, `POST /adjustments/{id}/submit`, `POST /adjustments/{id}/approve` (maker-checker), `POST /adjustments/{id}/reject`, `POST /adjustments/{id}/confirm` (posts adjustment movement), `POST /adjustments/{id}/cancel`
- Transfers: `GET /transfers`, `POST /transfers` (source != dest), `GET /transfers/{id}`, `POST /transfers/{id}/submit`, `POST /transfers/{id}/approve` (maker-checker), `POST /transfers/{id}/reject`, `POST /transfers/{id}/dispatch` (`IN_TRANSIT` + `TRANSFER_OUT`), `POST /transfers/{id}/receive` (supports partial receive + damage/loss), `POST /transfers/{id}/cancel`

### 4.10 Dashboard, Reports, Notifications & Audit (`/api/v1/dashboard`, `/reports`, `/notifications`, `/audit-logs`)
- Dashboard: `GET /dashboard/summary`, `GET /dashboard/inbound-outbound-chart`, `GET /dashboard/top-selling`, `GET /dashboard/slow-moving`
- Reports: `GET /reports/inventory`, `GET /reports/movements`, `GET /reports/purchases`, `GET /reports/sales`, `GET /reports/supplier-performance`, `GET /reports/export` (CSV UTF-8 with BOM for Excel)
- Notifications: `GET /notifications`, `GET /notifications/unread-count`, `PATCH /notifications/{id}/read`, `POST /notifications/read-all`, `DELETE /notifications/{id}`
- Audit Logs: `GET /audit-logs`, `GET /audit-logs/{id}` (read-only; `ADMIN` full access, `MANAGER` operational scope)

### 4.11 AI Integration (`/api/v1/ai`)
- `POST /api/v1/ai/forecast` — 7/14/30-day demand forecast (`AI_FORECAST_READ`)
- `POST /api/v1/ai/reorder-recommendations` — Reorder quantities & supplier suggestions (`AI_REORDER_READ`, advisory only)
- `POST /api/v1/ai/anomalies` — IsolationForest outlier & slow-moving stock detection (`AI_ANOMALY_READ`)
- `POST /api/v1/ai/assistant` — RBAC-scoped supply chain Q&A (`AI_ASSISTANT_ASK`; backend filters metrics by caller permissions & warehouse scope before calling FastAPI)
- `GET /api/v1/ai/history` — Paginated history of AI recommendation runs

---

## 5. Business Workflows & Data Integrity Guarantees

1. **Maker-Checker**: Enforced in service layer (`MakerCheckerValidator`) across Purchase Order, Sales Order, Stock Adjustment, and Stock Transfer approval/rejection (`createdBy != currentUsername`).
2. **Concurrency & Double-Confirm Prevention**: `InventoryTransactionServiceImpl` uses `PESSIMISTIC_WRITE` row locks on `stock_balances`, `INSERT IGNORE` idempotent row creation, and unique idempotency constraint `(reference_type, reference_id, reference_line_id, movement_type)` on `stock_movements`. Status transitions validate current status before execution inside `@Transactional`.
3. **Stock Reservation**: Approving a `SalesOrder` reserves available stock (`quantity_reserved += orderedQty`), preventing two concurrent orders from overselling the same inventory. Cancelling an unissued `SalesOrder` releases the reservation; confirming `GoodsIssue` consumes the reservation and reduces `quantity_on_hand`.
4. **Inter-Warehouse In-Transit Accounting**: Dispatching a `StockTransfer` deducts `quantity_on_hand` at the source (`TRANSFER_OUT`) and tracks `quantity_in_transit` on destination balances so stock is never double-counted before receipt.

---

## 6. Local Run Guide

### 6.1 Prerequisites
- Java 21, Maven 3.9+, MySQL 8.x (`iscms_db` & `iscms_test` initialized via `database/init/01-init.sql`), Python 3.12+ with `.venv` in `ai-service/`.
- Copy `backend/.env.example` to `backend/.env` and set strong `JWT_SECRET` (>= 32 chars) and `ADMIN_PASSWORD`.

### 6.2 Start AI Service (Port 8000)
```powershell
cd ai-service
.\.venv\Scripts\uvicorn.exe app.main:app --host 127.0.0.1 --port 8000
```

### 6.3 Build, Test & Run Backend (Port 8080)
```powershell
cd backend
mvn clean verify
# Run with env vars loaded from .env
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```
