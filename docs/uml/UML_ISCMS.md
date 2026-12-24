# Tài liệu Thiết kế UML — ISCMS

Tài liệu này tổng hợp các sơ đồ UML chuẩn hóa cho hệ thống **ISCMS (SmartWarehouseManagement)**, phản ánh chính xác kiến trúc và luồng xử lý thực tế trong mã nguồn.

---

## 1. Sơ đồ Kiến trúc Thành phần (Component / Architecture Diagram)

```mermaid
flowchart LR
    subgraph Client["Client Layer"]
        FE["Frontend SPA\n(React 19 + TS + Vite + Tailwind)\nPort 3000 / 5173"]
    end

    subgraph Backend["Backend Modular Monolith (Spring Boot 3.3.6 / Java 21 - Port 8081)"]
        SEC["security\n(Auth, JWT, RBAC, Users)"]
        MD["masterdata & warehouse\n(Products, Partners, Warehouses, Scope)"]
        INV["inventory\n(Ledger, Stocktake, Adjustment, Transfer)"]
        PUR["purchase\n(PO, Goods Receipt)"]
        SAL["sales\n(SO, Goods Issue)"]
        REP["reporting & notification & audit\n(Dashboard, CSV, Events, Audit Logs)"]
        AII["integration.ai\n(AiController, AiAnalyticsService, AiServiceClient)"]
    end

    subgraph AI["Stateless AI Service (Python 3.12 / FastAPI - Port 8000)"]
        FC["Forecasting Engine\n(MA / Linear / Ridge / Holdout Eval)"]
        RO["Reorder Engine\n(Safety Stock + Incoming PO Dedup)"]
        AN["Anomaly Detector\n(Z-Score / IsolationForest / Rules)"]
        CH["AI Assistant\n(RBAC-Grounded + Prompt Guard + LLM/Fallback)"]
    end

    subgraph DB["Persistence Layer"]
        MYSQL[("MySQL 8.0\niscms_db (Flyway V1-V11)")]
    end

    FE -->|"HTTPS / REST JSON\nBearer JWT"| SEC
    SEC --> MD
    PUR --> INV
    SAL --> INV
    REP --> INV
    AII -->|"HTTP + X-Internal-API-Key\n(RBAC-Scoped JSON Payload)"| AI
    Backend -->|"JDBC / JPA\nPessimistic Lock"| MYSQL
```

---

## 2. Sơ đồ Use Case Tổng quan (Use Case Diagram)

```mermaid
flowchart TB
    Admin(["ADMIN"])
    Manager(["MANAGER"])
    WhMgr(["WAREHOUSE_MANAGER"])
    WhStaff(["WAREHOUSE_STAFF"])
    Purch(["PURCHASING_STAFF"])
    Sales(["SALES_STAFF"])
    Clerk(["INVENTORY_CLERK"])

    UC_Auth["Đăng nhập / Phiên / Bảo mật"]
    UC_RBAC["Quản lý User, Role, Permission, Phạm vi kho"]
    UC_MD["Quản lý Sản phẩm, Danh mục, Kho, Đối tác"]
    UC_PO["Tạo & Gửi Đơn mua hàng (PO)"]
    UC_Approve["Phê duyệt PO / SO / Điều chỉnh / Chuyển kho\n(Maker-Checker)"]
    UC_GR["Lập & Xác nhận Nhập kho (GR)"]
    UC_SO["Tạo & Gửi Đơn bán hàng (SO)"]
    UC_GI["Lập, Xác nhận Xuất kho (GI) & Giao hàng"]
    UC_ST["Kiểm kê, Đề xuất Điều chỉnh & Chuyển kho"]
    UC_AI["AI Dự báo, Gợi ý nhập, Cảnh báo & Trợ lý AI"]
    UC_Rep["Dashboard, Báo cáo & Xuất CSV"]

    Admin --> UC_Auth & UC_RBAC & UC_MD & UC_Rep & UC_AI
    Manager --> UC_Auth & UC_Approve & UC_Rep & UC_AI
    WhMgr --> UC_Auth & UC_MD & UC_GR & UC_GI & UC_ST & UC_AI
    WhStaff --> UC_Auth & UC_GR & UC_GI
    Purch --> UC_Auth & UC_PO & UC_AI
    Sales --> UC_Auth & UC_SO
    Clerk --> UC_Auth & UC_ST & UC_AI
```

---

## 3. Sơ đồ Tuần tự (Sequence Diagrams)

### 3.1 Luồng Mua hàng -> Phê duyệt (Maker-Checker) -> Nhập kho (Goods Receipt)

```mermaid
sequenceDiagram
    actor Purch as PURCHASING_STAFF
    actor Mgr as MANAGER
    actor WhMgr as WAREHOUSE_MANAGER
    participant PO as PurchaseOrderService
    participant GR as GoodsReceiptService
    participant INV as InventoryTransactionService
    participant DB as MySQL (iscms_db)

    Purch->>PO: POST /api/v1/purchases (DRAFT)
    PO->>DB: Save PO + PO Items
    Purch->>PO: POST /api/v1/purchases/{id}/submit
    PO->>DB: Update status = PENDING_APPROVAL + Notify MANAGER

    Mgr->>PO: POST /api/v1/purchases/{id}/approve
    PO->>PO: MakerCheckerValidator (approver != creator)
    PO->>DB: Update status = APPROVED + AuditEvent

    WhMgr->>GR: POST /api/v1/receipts (linked to PO)
    GR->>DB: Save GoodsReceipt (DRAFT)
    WhMgr->>GR: POST /api/v1/receipts/{id}/confirm
    GR->>INV: addStock(product, warehouse, qty, unitCost, lot, expiry)
    INV->>DB: Pessimistic Lock stock_balances -> +on_hand, recalc avg_cost
    INV->>DB: Insert immutable stock_movements (INBOUND_RECEIPT)
    GR->>DB: Update PO received_qty & status (PARTIALLY_RECEIVED / COMPLETED)
    GR-->>WhMgr: 200 OK (CONFIRMED)
```

### 3.2 Luồng Bán hàng -> Giữ chỗ FEFO -> Xuất kho (Goods Issue)

```mermaid
sequenceDiagram
    actor Sales as SALES_STAFF
    actor Mgr as MANAGER
    actor WhMgr as WAREHOUSE_MANAGER
    participant SO as SalesOrderService
    participant GI as GoodsIssueService
    participant INV as InventoryTransactionService
    participant DB as MySQL

    Sales->>SO: POST /api/v1/sales (DRAFT) -> submit (PENDING_APPROVAL)
    SO->>INV: Check available = on_hand - reserved
    Mgr->>SO: POST /api/v1/sales/{id}/approve
    SO->>SO: MakerCheckerValidator
    SO->>INV: reserveStockFefo(warehouse, product, qty)
    INV->>DB: Lock & increment quantity_reserved (nearest expiry first)
    SO->>DB: Update SO status = APPROVED

    WhMgr->>GI: POST /api/v1/issues -> confirm
    GI->>INV: deductReservedStock(warehouse, product, qty)
    INV->>DB: Lock -> decrement quantity_on_hand & quantity_reserved
    INV->>DB: Insert stock_movements (OUTBOUND_ISSUE)
    GI-->>WhMgr: 200 OK (CONFIRMED)
    WhMgr->>GI: POST /api/v1/issues/{id}/deliver
    GI->>DB: delivery_status = DELIVERED + AuditEvent
```

### 3.3 Luồng AI Analytics & AI Assistant (RBAC-Scoped + Stateless)

```mermaid
sequenceDiagram
    actor User as Authenticated User
    participant FE as Frontend (/ai)
    participant AIC as AiController / AiAnalyticsService
    participant DB as MySQL
    participant PY as AI Service (FastAPI)

    User->>FE: Hỏi Trợ lý AI / Chạy Dự báo
    FE->>AIC: POST /api/v1/ai/chat (Bearer JWT)
    AIC->>AIC: Xác định allowed_scopes, denied_scopes & warehouse_scope
    AIC->>DB: Truy vấn số liệu thực tế CHỈ trong phạm vi quyền & kho
    AIC->>PY: POST /internal/v1/chat (Header: X-Internal-API-Key + JSON Context)
    PY->>PY: Kiểm tra Prompt Injection & Out-of-Scope
    PY->>PY: Tổng hợp câu trả lời (LLM hoặc Deterministic Fallback)
    PY-->>AIC: AssistantResponse (grounded, no DB write)
    AIC->>DB: Lưu ai_conversations & ai_messages
    AIC-->>FE: 200 OK (ApiResponse)
```

---

## 4. Sơ đồ Hoạt động: Quy trình Kiểm kê & Điều chỉnh tồn kho (Activity Diagram)

```mermaid
flowchart TD
    A(["Bắt đầu phiên kiểm kê"]) --> B["Tạo Stocktake (DRAFT)\nSnapshot system_quantity"]
    B --> C["Bắt đầu kiểm đếm (IN_PROGRESS)"]
    C --> D["Nhân viên kiểm kê nhập counted_quantity & variance_reason"]
    D --> E["Hoàn tất kiểm kê (COMPLETED)\nTự động tính variance = counted - system"]
    E --> F{"Có chênh lệch\nvariance != 0?"}
    F -- "Không" --> Z(["Kết thúc — Kho khớp sổ sách"])
    F -- "Có" --> G["Đề xuất Phiếu điều chỉnh\n(StockAdjustment: DRAFT -> PENDING_APPROVAL)"]
    G --> H{"MANAGER / WH_MANAGER\nPhê duyệt (Maker-Checker)?"}
    H -- "Từ chối" --> I["REJECTED (ghi lý do)"] --> Z
    H -- "Duyệt" --> J["APPROVED -> Confirm Adjustment"]
    J --> K["Cập nhật stock_balances\nGhi sổ cái ADJUSTMENT_IN / ADJUSTMENT_OUT"] --> Z
```

---

## 5. Sơ đồ Triển khai (Deployment Diagram — Docker Compose)

```mermaid
flowchart TB
    Browser["Trình duyệt người dùng\n(Chrome / Edge)"]

    subgraph DockerHost["Docker Host (Bridge Network: iscms-net)"]
        C_FE["Container: iscms-frontend\nNginx 1.27 Alpine\nHost :3000 -> :80"]
        C_BE["Container: iscms-backend\nEclipse Temurin 21 JRE Alpine\nHost :8081 -> :8080\nProfile: docker"]
        C_AI["Container: iscms-ai-service\nPython 3.12 Slim + Uvicorn\nHost :8000 -> :8000"]
        C_DB["Container: iscms-mysql\nMySQL 8.0\nHost :3306 -> :3306\nVolume: iscms_mysql_data"]
    end

    Browser -->|"HTTP :3000"| C_FE
    Browser -->|"REST API :8081"| C_BE
    C_BE -->|"JDBC mysql:3306"| C_DB
    C_BE -->|"HTTP ai-service:8000\nX-Internal-API-Key"| C_AI
```
