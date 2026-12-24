# Software Requirements Specification (SRS) — ISCMS

**Tên dự án**: Intelligent Supply Chain & Smart Warehouse Management System (ISCMS)  
**Môn học**: Công nghệ phần mềm — Trường Đại học Sư phạm Kỹ thuật TP.HCM (HCMUTE)  
**Phiên bản**: 1.0  
**Ngày cập nhật**: 16/12/2026  

---

## 1. Giới thiệu (Introduction)

### 1.1 Mục đích
Tài liệu này đặc tả đầy đủ các yêu cầu chức năng (Functional Requirements), yêu cầu phi chức năng (Non-Functional Requirements), quy tắc nghiệp vụ (Business Rules) và phân quyền (RBAC) của hệ thống **ISCMS** phục vụ nghiệm thu và bảo vệ đồ án Công nghệ phần mềm.

### 1.2 Phạm vi hệ thống
ISCMS giải quyết bài toán vận hành chuỗi cung ứng và quản lý kho đa điểm cho doanh nghiệp vừa và nhỏ:
- Quản lý tập trung danh mục sản phẩm, đơn vị tính, nhà cung cấp, khách hàng, kho và vị trí lưu trữ (Zone/Aisle/Rack/Bin).
- Kiểm soát vòng đời đơn mua hàng (PO), nhập kho (Goods Receipt), đơn bán hàng (SO), xuất kho (Goods Issue) với cơ chế **Maker-Checker** (người tạo không tự duyệt) và **FEFO** (hết hạn trước xuất trước).
- Ghi nhận sổ cái tồn kho bất biến (`stock_movements`), kiểm kê (`stocktakes`), điều chỉnh tồn (`stock_adjustments`) và chuyển kho nội bộ (`stock_transfers`).
- Tích hợp **AI Service** độc lập để dự báo nhu cầu (7/14/30 ngày), gợi ý đặt hàng lại (Smart Reorder), phát hiện bất thường tồn kho và Trợ lý AI phân tích số liệu tuân thủ nghiêm ngặt RBAC.

---

## 2. Các tác nhân & Vai trò RBAC (Actors & 7 Standardized Roles)

Hệ thống chuẩn hóa **7 vai trò hệ thống** (seeded qua Flyway `V2`/`V3`) kết hợp phân quyền chi tiết (~75 permissions) và phạm vi kho (`user_warehouses`):

| Vai trò (`roles.code`) | Phạm vi kho | Quyền hạn & Trách nhiệm chính |
|---|---|---|
| `ADMIN` | Toàn cục (Global) | Quản trị người dùng, vai trò, phân quyền, gán kho, xem toàn bộ báo cáo, AI và Audit Log. |
| `MANAGER` | Toàn cục (Global) | Phê duyệt PO, SO, Điều chỉnh tồn, Chuyển kho; xem Dashboard, Báo cáo, Định giá tồn kho, AI Analytics. |
| `WAREHOUSE_MANAGER` | Theo kho được gán | Quản lý kho/vị trí, xác nhận Nhập/Xuất kho, duyệt/xác nhận Kiểm kê, Điều chỉnh, Chuyển kho, quản lý cảnh báo AI. |
| `WAREHOUSE_STAFF` | Theo kho được gán | Tạo/gửi phiếu nhập kho (GR), phiếu xuất kho (GI), thực hiện xuất/nhận hàng chuyển kho, xem tồn kho. |
| `PURCHASING_STAFF` | Theo kho được gán | Quản lý Nhà cung cấp, tạo/gửi/hủy Đơn mua hàng (PO), xem gợi ý nhập hàng AI (Reorder). |
| `SALES_STAFF` | Theo kho được gán | Quản lý Khách hàng, tạo/gửi/hủy/hoàn tất Đơn bán hàng (SO), theo dõi tồn khả dụng. |
| `INVENTORY_CLERK` | Theo kho được gán | Tạo/thực hiện phiên kiểm kê (Stocktake), nhập số đếm thực tế, đề xuất điều chỉnh tồn, xem cảnh báo bất thường AI. |

---

## 3. Yêu cầu chức năng (Functional Requirements)

| Mã | Module | Yêu cầu chức năng chi tiết |
|---|---|---|
| **FR-01** | **Xác thực & Phiên làm việc** | Đăng nhập JWT (`ACCESS` 15 phút, `REFRESH` 7 ngày xoay vòng + phát hiện tái sử dụng token), đăng xuất 1 phiên hoặc tất cả phiên (`logout-all`), đổi mật khẩu, quên/đặt lại mật khẩu, khóa tạm thời sau 5 lần sai trong 15 phút, xem lịch sử đăng nhập và quản lý phiên đang hoạt động. |
| **FR-02** | **Quản trị User & RBAC** | CRUD tài khoản, khóa/mở khóa/ngừng hoạt động tài khoản, gán vai trò, CRUD vai trò tùy chỉnh, gán ma trận quyền (grouped permissions), gán phạm vi kho cho từng nhân viên (`user_warehouses`). |
| **FR-03** | **Danh mục & Đối tác** | CRUD Danh mục (`categories`), Đơn vị tính (`units`), Sản phẩm (`products` — SKU duy nhất, giá nhập/bán, `min_stock_level`, cờ `track_expiry`), Nhà cung cấp (`suppliers` + lịch sử PO/GR), Khách hàng (`customers` + lịch sử SO). |
| **FR-04** | **Kho & Vị trí lưu trữ** | CRUD Kho (`warehouses`) và Vị trí (`warehouse_locations` theo Zone/Aisle/Rack/Bin), bật/tắt trạng thái kho, tra cứu phạm vi kho của người dùng. |
| **FR-05** | **Mua hàng & Nhập kho** | Tạo PO (`DRAFT`), gửi duyệt (`PENDING_APPROVAL`), phê duyệt/từ chối (`APPROVED`/`REJECTED` — bắt buộc Maker-Checker), hủy PO. Lập Phiếu nhập kho (`GoodsReceipt`) theo PO đã duyệt, hỗ trợ nhập từng phần (partial receipt), ghi nhận số lô/hạn sử dụng, xác nhận nhập kho để tăng `quantity_on_hand`, cập nhật giá vốn bình quân gia quyền (`average_unit_cost`) và ghi sổ cái `INBOUND_RECEIPT`. |
| **FR-06** | **Bán hàng & Xuất kho** | Tạo SO (`DRAFT`), gửi duyệt (`PENDING_APPROVAL`), kiểm tra tồn khả dụng (`available = on_hand - reserved`), phê duyệt SO (Maker-Checker + tự động giữ chỗ tồn kho `quantity_reserved` theo FEFO). Lập Phiếu xuất kho (`GoodsIssue`), xác nhận xuất kho trừ `on_hand` & `reserved`, ghi sổ cái `OUTBOUND_ISSUE`, cập nhật trạng thái giao hàng (`DELIVERED`) và hoàn tất SO. |
| **FR-07** | **Tồn kho & Sổ cái** | Xem tổng quan tồn kho theo sản phẩm/kho, chi tiết số dư theo lô/vị trí/hạn sử dụng, lọc hàng tồn thấp (`lowStockOnly`), hết hàng (`outOfStockOnly`), hàng sắp hết hạn (`expiring`), định giá tồn kho (`valuation`), và tra cứu sổ cái biến động bất biến (`stock_movements`). |
| **FR-08** | **Kiểm kê, Điều chỉnh & Chuyển kho** | **Kiểm kê (`Stocktake`)**: Tạo phiên -> Bắt đầu -> Nhập số đếm thực tế -> Hoàn tất (tự tính chênh lệch) -> Đề xuất phiếu điều chỉnh. **Điều chỉnh (`StockAdjustment`)**: Tạo -> Gửi duyệt -> Duyệt (Maker-Checker) -> Xác nhận cập nhật tồn. **Chuyển kho (`StockTransfer`)**: Tạo -> Gửi duyệt -> Duyệt (Maker-Checker) -> Xuất đi (`IN_TRANSIT`) -> Nhận tại kho đích. |
| **FR-09** | **Dashboard & Báo cáo** | Dashboard KPI tổng quan, biểu đồ Nhập/Xuất theo thời gian, Top sản phẩm bán chạy, Sản phẩm bán chậm. Báo cáo Tồn kho, Biến động kho, Mua hàng, Bán hàng, Hiệu suất Nhà cung cấp và xuất file CSV UTF-8 tương thích Excel (chống CSV Formula Injection). |
| **FR-10** | **AI Dự báo, Gợi ý nhập & Bất thường** | Dự báo nhu cầu 7/14/30 ngày (tự động chọn mô hình tốt nhất dựa trên holdout MAE/RMSE/WAPE); Gợi ý nhập hàng thông minh (tính tồn khả dụng + hàng đang về PO để tránh đặt trùng); Phát hiện bất thường (`OUT_OF_STOCK`, `LOW_STOCK`, `OVERSTOCK`, `SLOW_MOVING`, `DEMAND_SPIKE`, `ABNORMAL_MOVEMENT`) kèm quản lý trạng thái cảnh báo (`OPEN`/`ACKNOWLEDGED`/`RESOLVED`/`DISMISSED`). |
| **FR-11** | **Trợ lý AI (AI Assistant)** | Hỏi đáp tiếng Việt trên dữ liệu kho/đơn hàng thực tế đã được Backend lọc theo RBAC & phạm vi kho; hỗ trợ lưu hội thoại (`ai_conversations`/`ai_messages`); chống Prompt Injection; từ chối câu hỏi ngoài phạm vi/không đủ quyền; fallback xác định (deterministic) khi không cấu hình LLM bên ngoài. |
| **FR-12** | **Thông báo & Nhật ký kiểm toán** | Thông báo in-app theo sự kiện quy trình (PO/SO/GR/GI/Stocktake/Adjustment/Transfer), đánh dấu đã đọc. Ghi nhận `audit_logs` bất đồng bộ cho các hành động bảo mật và nghiệp vụ kèm `trace_id` và `ip_address`. |

---

## 4. Quy tắc nghiệp vụ cốt lõi (Core Business Rules)

1. **BR-01 (Maker-Checker)**: Người tạo chứng từ (PO, SO, StockAdjustment, StockTransfer) không được phép tự phê duyệt chứng từ đó (`MakerCheckerValidator`).
2. **BR-02 (Immutable Inventory Ledger)**: Mọi thay đổi tồn kho thực tế bắt buộc đi qua `InventoryTransactionService` trong một database transaction, sử dụng Pessimistic Lock trên `stock_balances`, đảm bảo tồn kho không âm và ghi bản ghi bất biến vào `stock_movements` có khóa chống trùng lặp (`uk_stock_movements_idempotency`).
3. **BR-03 (FEFO Reservation)**: Khi duyệt SO, hệ thống tự động ưu tiên giữ chỗ các lô có `expiry_date` gần nhất trước.
4. **BR-04 (AI Zero-DB-Write & RBAC Grounding)**: `ai-service` hoàn toàn stateless, không kết nối MySQL và không có quyền ghi dữ liệu. Mọi đề xuất AI chỉ mang tính tham khảo (human-in-the-loop).

---

## 5. Yêu cầu phi chức năng (Non-Functional Requirements)

- **NFR-01 (Bảo mật)**: Mật khẩu băm BCrypt (cost 10); JWT ký HS256 với secret >= 256-bit được kiểm tra lúc khởi động (`JwtSecretValidator`); Refresh Token băm SHA-256 trong DB; API nội bộ Backend ↔ AI Service bảo vệ bằng `X-Internal-API-Key`; chống SQL Injection bằng JPA/NamedParameterJdbcTemplate; chống CSV Formula Injection.
- **NFR-02 (Kiến trúc & Bảo trì)**: Backend tuân thủ ranh giới module (Modular Monolith) được kiểm chứng tự động bằng **ArchUnit** (`ModularArchitectureTest`). Schema DB quản lý hoàn toàn qua Flyway `V1`–`V11` với `hibernate.ddl-auto: validate`.
- **NFR-03 (Hiệu năng)**: Thời gian phản hồi API truy vấn chuẩn < 500ms trên dữ liệu chuẩn; hỗ trợ phân trang (`PageResponse`) cho các bảng dữ liệu lớn; `spring.jpa.open-in-view: false`; AI Service có timeout kết nối 3s / đọc 15s và fallback 503 an toàn.
- **NFR-04 (Khả năng triển khai)**: Đóng gói hoàn chỉnh bằng Docker & Docker Compose (4 containers có `healthcheck`), có thể khởi chạy trên máy mới trong vòng < 5 phút.
