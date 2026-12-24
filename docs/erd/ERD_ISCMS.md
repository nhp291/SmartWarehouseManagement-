# Thiết kế Cơ sở dữ liệu & Sơ đồ ERD — ISCMS

**Hệ quản trị CSDL**: MySQL 8.0 (`InnoDB`, `utf8mb4_unicode_ci`)  
**Quản lý phiên bản Schema**: Flyway Migrations (`V1` – `V11`) trong `backend/src/main/resources/db/migration/`  
**Chính sách Hibernate**: `spring.jpa.hibernate.ddl-auto: validate` (không tự động sửa schema ở runtime).

---

## 1. Sơ đồ Thực thể Kết hợp (ERD — Mermaid)

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    roles ||--o{ role_permissions : grants
    permissions ||--o{ role_permissions : granted_by
    users ||--o{ refresh_tokens : owns
    users ||--o{ password_reset_tokens : requests
    users ||--o{ user_warehouses : scoped_to
    warehouses ||--o{ user_warehouses : restricts
    warehouses ||--o{ warehouse_locations : contains

    categories ||--o{ products : classifies
    units ||--o{ products : measures
    products ||--o{ stock_balances : tracked_in
    warehouses ||--o{ stock_balances : holds
    warehouse_locations ||--o{ stock_balances : locates
    products ||--o{ stock_movements : ledger_for
    warehouses ||--o{ stock_movements : occurs_at

    suppliers ||--o{ purchase_orders : supplies
    warehouses ||--o{ purchase_orders : receives_into
    purchase_orders ||--o{ purchase_order_items : contains
    purchase_orders ||--o{ goods_receipts : fulfilled_by
    goods_receipts ||--o{ goods_receipt_items : details

    customers ||--o{ sales_orders : places
    warehouses ||--o{ sales_orders : ships_from
    sales_orders ||--o{ sales_order_items : contains
    sales_orders ||--o{ goods_issues : fulfilled_by
    goods_issues ||--o{ goods_issue_items : details

    warehouses ||--o{ stocktakes : audited_by
    stocktakes ||--o{ stocktake_items : counts
    warehouses ||--o{ stock_adjustments : adjusts
    stock_adjustments ||--o{ stock_adjustment_items : lines
    warehouses ||--o{ stock_transfers : transfers
    stock_transfers ||--o{ stock_transfer_items : lines

    users ||--o{ notifications : receives
    users ||--o{ ai_conversations : starts
    ai_conversations ||--o{ ai_messages : contains
    products ||--o{ ai_recommendations : analyzed_for
    products ||--o{ ai_inventory_alerts : alerted_for
```

---

## 2. Danh mục Bảng & Phân nhóm theo Flyway Migration (`V1`–`V11`)

| Migration | Nhóm nghiệp vụ | Các bảng chính | Mục đích & Ràng buộc nổi bật |
|---|---|---|---|
| **V1–V3** | Auth, RBAC & Audit | `users`, `roles`, `permissions`, `user_roles`, `role_permissions`, `refresh_tokens`, `password_reset_tokens`, `audit_logs` | 7 vai trò chuẩn hóa (`ADMIN`, `MANAGER`, `WAREHOUSE_MANAGER`, `WAREHOUSE_STAFF`, `PURCHASING_STAFF`, `SALES_STAFF`, `INVENTORY_CLERK`), khóa brute-force, xoay vòng Refresh Token (SHA-256), lưu `module`/`old_value`/`new_value`/`trace_id` trên `audit_logs`. |
| **V4** | Master Data & Warehouse | `categories`, `units`, `products`, `suppliers`, `customers`, `warehouses`, `warehouse_locations`, `user_warehouses` | Ràng buộc duy nhất `uk_products_sku`, `uk_warehouses_code`, `uk_warehouse_locations_wh_code`, khóa ngoại `ON DELETE RESTRICT` bảo vệ dữ liệu đang phát sinh giao dịch. |
| **V5** | Sổ cái Tồn kho | `stock_balances`, `stock_movements` | `stock_balances.balance_key` (`productId:warehouseId:locationId:lotNumber`) duy nhất; theo dõi `quantity_on_hand`, `quantity_reserved`, `quantity_in_transit`, `average_unit_cost`. `stock_movements` bất biến có `uk_stock_movements_idempotency` chống ghi trùng. |
| **V6** | Mua hàng & Nhập kho | `purchase_orders`, `purchase_order_items`, `goods_receipts`, `goods_receipt_items` | Lưu `created_by`, `approved_by`, `rejected_reason`, hỗ trợ nhập nhiều đợt (`received_quantity`), số lô & hạn sử dụng (`lot_number`, `expiry_date`), ghi nhận thiếu/hư hỏng (`shortage_quantity`, `damaged_quantity`). |
| **V7** | Bán hàng & Xuất kho | `sales_orders`, `sales_order_items`, `goods_issues`, `goods_issue_items` | Lưu `reserved` khi duyệt SO, hỗ trợ xuất nhiều đợt (`issued_quantity`), trạng thái giao hàng (`delivery_status`). |
| **V8** | Vận hành kho nội bộ | `stocktakes`, `stocktake_items`, `stock_adjustments`, `stock_adjustment_items`, `stock_transfers`, `stock_transfer_items` | Liên kết `stock_adjustments.stocktake_id -> stocktakes.id`; chuyển kho theo dõi 2 giai đoạn `DISPATCHED` (`in_transit`) -> `RECEIVED`. |
| **V9** | Thông báo & Báo cáo | `notifications` + Permissions `REPORT_*`, `AUDIT_*` | Thông báo theo `recipient_user_id`, liên kết `reference_type`/`reference_id`, hỗ trợ ẩn (`is_hidden`) & đánh dấu đã đọc (`is_read`). |
| **V10** | AI Integration | `ai_recommendations` + Permissions `AI_*` | Lưu lịch sử kết quả dự báo, đề xuất nhập hàng và bất thường kèm JSON payload & người yêu cầu. |
| **V11** | AI Module Complete | `ai_conversations`, `ai_messages`, `ai_inventory_alerts` + Permission `AI_ALERT_MANAGE` | Lưu hội thoại trợ lý AI theo từng `user_id` (ownership isolation) và quản lý vòng đời cảnh báo tồn kho (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`, `DISMISSED`). |

---

## 3. Chỉ mục hiệu năng chính (Key Indexes)

- `idx_products_category_id`, `idx_products_status`, `idx_products_name`
- `idx_stock_balances_product`, `idx_stock_balances_warehouse`, `idx_stock_balances_expiry` (tối ưu truy vấn FEFO và hàng sắp hết hạn)
- `idx_stock_movements_prod_wh`, `idx_stock_movements_ref`, `idx_stock_movements_at` (tối ưu chuỗi thời gian cho Dashboard & AI Forecast)
- `idx_audit_logs_event_type`, `idx_audit_logs_actor_user_id`, `idx_audit_logs_created_at`
- `idx_refresh_tokens_user_id`, `idx_refresh_tokens_family_id` (tối ưu phát hiện token reuse)
