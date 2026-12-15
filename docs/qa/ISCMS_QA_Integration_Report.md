# ISCMS – System Integration & QA Report

- **Date:** 2026-12-15
- **Branch:** `feature/backend-update`
- **Role:** Senior QA Engineer & Integration Engineer
- **System Under Test:**
  - Frontend: React 19 + TypeScript + Vite (`http://localhost:5173`)
  - Backend: Spring Boot 3.3.6 / Java 21 (`http://127.0.0.1:8081` dev / `127.0.0.1:8082` QA)
  - Database: MySQL 8.0 (`iscms_db` & `iscms_test`, Flyway V1–V11, `ddl-auto: validate`)
  - AI Service: Python 3.12.6 + FastAPI + scikit-learn + Pandas (`http://127.0.0.1:8000`)

---

## 1. Test Plan

### 1.1 Objectives
Verify end-to-end integration, functional correctness, transactional integrity, concurrency locking, RBAC/warehouse-scope security, and error handling across all 20 required areas after completing Frontend, Backend, Database, and AI Service development.

### 1.2 Test Environments & Suites Executed
1. **Python AI Unit & Security Suite (`pytest -v`)** against `ai-service/`.
2. **Backend Maven Verification (`mvn verify`)** covering JUnit 5 service tests, MockMvc integration tests, Flyway v1→v11 migrations, Hibernate schema validation, and ArchUnit boundary rules against MySQL `iscms_test`.
3. **Frontend Static & Production Build Verification** (`oxlint`, `tsc -b`, `vite build`).
4. **Live Multi-Process E2E Integration Harness (`live_qa_suite.py`)** executing 31 HTTP test cases + multi-threaded race-condition test directly against running Spring Boot JAR (`:8082` -> MySQL `iscms_test` -> FastAPI `:8000`) plus live dev endpoints (`:8081` / `:5173` / `:8000`).
5. **Browser UI Automation Check**: Attempted via `chrome_devtools` MCP against `http://localhost:5173/login` (**BLOCKED** because host Chrome had no active remote debugging port / `DevToolsActivePort` missing). Live HTTP serving (`200 OK`), CORS preflight, and live `:8081` API parity verified directly.

---

## 2. Bug Report & Resolution Log

| Bug ID | Severity | Area | Description & Root Cause | Resolution | Status |
|---|---|---|---|---|---|
| **BUG-01** | **Critical** | DB / Backend Boot | `backend/.env` pointed `DB_NAME=SmartWarehouseManagement` & `DB_USERNAME=root`, hitting a non-Flyway schema (`FlywayException: Found non-empty schema(s) smartwarehousemanagement but no schema history table`). | Updated `backend/.env` to official `iscms_db` + `iscms_user` from `01-init.sql`; verified Flyway v10→v11 migration and `ddl-auto: validate` pass cleanly. | **Fixed & Verified** |
| **BUG-02** | **High** | Port Conflict / Integration | Port `8080` is occupied on host by Apache `httpd` (PID `5636`), causing Spring Boot startup failure (`Port 8080 was already in use`) and Frontend `404` on `/api/v1/health/ecosystem`. | Standardized dev Backend to port **`8081`**, `frontend/.env` (`VITE_API_BASE_URL=http://localhost:8081/api/v1`), `ai-service/.env` CORS (`http://localhost:8081,http://localhost:5173`), and synced `.env.example` / `frontend/.env.example` / `ai-service/.env.example`. | **Fixed & Verified** |
| **BUG-03** | **High** | Windows `.env` Encoding | Writing `backend/.env` with UTF-8 BOM (`EF BB BF`) caused Spring Boot `optional:file:.env[.properties]` to parse line 1 as `\uFEFFSERVER_PORT`, silently ignoring `SERVER_PORT=8081` and crashing on `8080`. | Stripped UTF-8 BOM from `backend/.env`, `ai-service/.env`, `frontend/.env`, and all `.env.example` files; verified Backend Tomcat binds `8081`. | **Fixed & Verified** |
| **BUG-04** | **Medium** | Root Env Drift | Root `.env` uses legacy variable names (`MYSQL_HOST`, `MYSQL_DATABASE`, `BACKEND_PORT`, `JWT_EXPIRATION_MS`) rather than `application.yml` keys (`DB_HOST`, `DB_NAME`, `SERVER_PORT`, `JWT_ACCESS_EXPIRATION_MS`). | Synchronized root `.env.example`, `ai-service/.env.example`, and `frontend/.env.example`; verified service-local `.env` files work cleanly. Root `.env` should be re-copied from `.env.example` if Docker Compose is used later. | **Mitigated / Documented** |
| **BUG-05** | **Low** | Frontend Scope / Perf | (a) Frontend has no `/audit-logs` view yet (`AUDIT_READ` permission exists, Backend API `PASS`). (b) Vite build warns on main chunk size (`~1.23 MB`). (c) Automated Chrome DevTools click-through blocked by missing remote debugging session. | Documented cleanly as backlog/observational items; core 30-item UI roadmap compiles with `0` lint/TS errors. | **Open (Low / Backlog)** |

---

## 3. Live E2E Test Cases & Results (31 / 31 PASS)

| Test ID | Area | Scenario | Expected Result | Actual Result | Status |
|---|---|---|---|---|---|
| TC-ENV-01 | Environment & Docs | Dev Swagger UI reachable on `:8081` | HTTP 200 | HTTP 200 | PASS |
| TC-ENV-02 | CORS Frontend-Backend | CORS preflight allows `http://localhost:5173` | 200 + `Allow-Origin=http://localhost:5173` | HTTP 200, `Allow-Origin=http://localhost:5173` | PASS |
| TC-SEC-01 | AI Internal Auth | Direct call to FastAPI `/internal/v1` without `X-Internal-API-Key` | HTTP 401 | HTTP 401 | PASS |
| TC-ENV-03 | Backend-DB-AI Health | QA Backend ecosystem health UP (MySQL + AI Service) | Backend UP, DB UP, AI UP | `status=UP`, `database=UP`, `aiService=UP` (`numpy 2.2.1`, `pandas 2.2.3`, `scikit_learn 1.6.0`) | PASS |
| TC-AUTH-01 | Authentication | Unauthenticated `/users` rejected | HTTP 401 | HTTP 401 | PASS |
| TC-AUTH-02 | Authentication | Valid ADMIN login succeeds without exposing `passwordHash` | 200 + `accessToken` + no `passwordHash` | HTTP 200 | PASS |
| TC-AUTH-03 | JWT Refresh Security | Refresh rotates token & reuse of old token fails | First 200, reuse 401 | `first=200, reuse=401` | PASS |
| TC-USER-01 | User CRUD | Create staff users across 6 distinct operational roles | All HTTP 201 | `[201, 201, 201, 201, 201, 201, 201]` | PASS |
| TC-SEC-02 | Brute-Force Lockout | Account locks on 5 consecutive wrong logins & blocks valid password | 6th login 401/423/locked | 5 wrong=`[401..401]`, valid after lock=`423 (ERR_ACCOUNT_LOCKED)` | PASS |
| TC-RBAC-01 | RBAC Authorization | `PURCHASING_STAFF` forbidden from `/users` | HTTP 403 | HTTP 403 | PASS |
| TC-MD-01 | Master Data Validation | Create products + duplicate SKU blocked (409) | 201, 201, 409 | `p1=201, p2=201, dup=409` | PASS |
| TC-SEARCH-01 | Search & Pagination | Product search keyword & pagination returns exact match | `totalElements=1`, `sku=SKU-QA-01` | `total=1, page=0, size=1` | PASS |
| TC-MD-02 | Referential Integrity | Delete referenced Category blocked | HTTP 409/422 | HTTP 409 | PASS |
| TC-SCOPE-01 | Warehouse Scope | User assigned only to WH-HN cannot query WH-HCM inventory | Assign 200, WH-HCM query 403 | `assign=200, wh2_query=403` | PASS |
| TC-PUR-01 | Purchase Guard | Cannot create Goods Receipt from DRAFT PO | HTTP 422/409 | HTTP 422 | PASS |
| TC-MC-01 | Maker-Checker | Creator cannot self-approve own PO even as ADMIN | HTTP 422/403 | HTTP 422 (`ERR_BUSINESS_RULE`) | PASS |
| TC-PUR-02 | Purchase Reject | Manager rejects another creator's pending PO | HTTP 200, `status=REJECTED` | HTTP 200, `status=REJECTED` | PASS |
| TC-GR-01 | Partial Receipt & Idempotency | Partial receipt (12/20) sets PO=`PARTIALLY_RECEIVED`, duplicate confirm blocked, stock=12 | conf1=200, dup=409/422, stock=12 | `conf1=200, dup=409, poStatus=PARTIALLY_RECEIVED, onHand=12.0` | PASS |
| TC-GR-02 | Over-Receipt Guard | Cannot receive > remaining PO qty (10 > 8) | HTTP 422/400 | HTTP 422 | PASS |
| TC-SAL-01 | Oversell Guard | Cannot approve SO exceeding available stock (999 > 12) | HTTP 409/422 | `submit->approve=422` | PASS |
| TC-GI-01 | Issue Guard | Cannot create Goods Issue from DRAFT SO | HTTP 422/409 | HTTP 422 | PASS |
| TC-GI-02 | Goods Issue & Idempotency | Confirm GI deducts stock (12 -> 7) & blocks duplicate confirm | conf=200, dup=409/422, onHand=7 | `conf=200, dup=409, onHand=7.0` | PASS |
| TC-CONC-01 | Concurrency Row Lock | Two parallel SO approvals (5 + 5 vs 7 available) | `[200, 409/422]` & `available >= 0` | `codes=[200, 422], available=2.0, reserved=5.0` | PASS |
| TC-ST-01 | Stocktake Integrity | Completing stocktake records variance (-1) without mutating balance | complete=200, onHand=7.0 | `complete=200, onHand=7.0` | PASS |
| TC-ADJ-01 | Stock Adjustment | Maker-checker + confirm updates balance (7 -> 6) | self=403/422, mgr=200, conf=200, onHand=6 | `self=403, mgr=200, conf=200, onHand=6.0` | PASS |
| TC-TR-01 | Stock Transfer | Same-warehouse blocked; dispatch & partial receive (2/3) updates WH2=2 | same=400/422, disp=200, recv=200, wh2=2 | `same=422, disp=200, recv=200, wh2=2.0` | PASS |
| TC-NOTIF-01 | Notifications | Manager receives workflow notifications | HTTP 200 & non-empty | `status=200, count=11` | PASS |
| TC-RPT-01 | Reports & CSV Export | Dashboard summary + CSV UTF-8 export | dash=200, csv=200 & contains `SKU-QA-01` | `dash=200, csv=200, len=313` | PASS |
| TC-AI-01 | Live Backend <-> FastAPI | Forecast(14d), Reorder, Anomaly Alerts, Chat & Overview via FastAPI | All 200, scoped clerk denies PURCHASE/SALES | `fc=200, re=200, an=200, alerts=2, chatScopes=['INVENTORY','REPORT']/['PURCHASE','SALES']` | PASS |
| TC-AI-02 | AI Chat Ownership | Other user cannot access private AI conversation | HTTP 403 | HTTP 403 | PASS |
| TC-AUDIT-01 | Audit Immutability | ADMIN reads logs, CLERK forbidden (403), DELETE rejected (404/405) | admin=200, clerk=403, del=404/405 | `admin=200 (count=71), clerk=403, del=405` | PASS |

---

## 4. Regression & Build Verification Summary

| Suite | Scope | Result |
|---|---|---|
| `ai-service\.venv\Scripts\python.exe -m pytest -v` | FastAPI health, internal key auth, forecasting, reorder, anomalies, Vietnamese chat/LLM fallback | **16/16 PASSED** |
| `backend` -> `mvn verify` | Full Backend unit + integration + concurrency + ArchUnit suite on MySQL `iscms_test` | **58/58 PASSED**, BUILD SUCCESS |
| `frontend` -> `npm run lint` + `npm run build` | `oxlint` (103 files) + `tsc -b` + `vite build` | **0 errors** (12 warnings), built cleanly |
| Dev stack smoke (`:5173` / `:8081` / `:8000` / `iscms_db`) | Vite HTML `200`, Backend ecosystem `UP`, `admin` login `200`, `ai/chat` UTF-8 `200` | **Verified PASS** |
