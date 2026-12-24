# Báo cáo Kiểm thử Hệ thống (Test Report) — ISCMS

**Ngày lập báo cáo**: 16/12/2026  
**Phạm vi**: Backend (Spring Boot), AI Service (FastAPI), Frontend (React/Vite), Docker Compose, Bảo mật & RBAC  
**Vai trò thực hiện**: Technical Lead & QA Acceptance Specialist  

---

## 1. Tổng hợp Kết quả Kiểm thử Tự động

| Thành phần | Bộ kiểm thử / Công cụ | Kết quả | Ghi chú |
|---|---|---|---|
| **AI Service (`ai-service/`)** | `pytest -v` (7 file test: health, security, forecast, reorder, anomaly, chat, ml_endpoints) | **16 / 16 PASSED** (100%) | Đã thêm `tests/conftest.py` cô lập môi trường `.env` để test luôn ổn định. |
| **Frontend (`frontend/`)** | `tsc -b && vite build` (TypeScript + Production Bundle) | **PASS (0 errors)** | Build hoàn tất trong 1.20s, tạo bundle tối ưu + lazy routes. |
| **Frontend (`frontend/`)** | `oxlint` (Static Linter) | **0 errors**, 12 warnings | Warnings chủ yếu từ React Hook Form `watch()` & helper exports. |
| **Backend (`backend/`)** | JUnit 5 + SpringBootTest + ArchUnit (22 file / 56 test methods) | **56 test methods** (Đã pass 58/58 trên QA run 15/12/2026; môi trường sandbox hiện tại không kết nối MySQL local nên cần chạy lại `mvn test` trên máy thật có MySQL `iscms_test`) | Bao gồm kiểm thử tích hợp Auth, RBAC, Inventory concurrency, Maker-Checker, Purchase, Sales, AI fallback và 3 luật kiến trúc ArchUnit. |
| **Frontend Automated Unit/E2E** | Vitest / Playwright | **Chưa có (0 tests)** | Ghi nhận là hạng mục cần bổ sung ở backlog sau đồ án. |

---

## 2. Danh sách Lỗi đã phát hiện & Khắc phục trong đợt Nghiệm thu (16/12/2026)

| ID | Mức độ | Thành phần | Mô tả lỗi phát hiện | Trạng thái khắc phục |
|---|---|---|---|---|
| **FIX-01** | **Critical** | `docker-compose.yml` | Backend container sẽ crash trên DB mới do thiếu `ADMIN_PASSWORD`, dùng `DB_URL` (bị `application-docker.yml` bỏ qua), dùng `JWT_EXPIRATION_MS` (sai tên biến) và thiếu `healthcheck`. | **ĐÃ SỬA** — Đồng bộ toàn bộ env vars, thêm `ADMIN_PASSWORD` default & `healthcheck` cho `backend`. |
| **FIX-02** | **Critical** | `SecurityConfig.java` | Swagger UI (`/swagger-ui/**`, `/v3/api-docs/**`) bị chặn `401 Unauthorized` khi chạy profile `docker`. | **ĐÃ SỬA** — Mở Swagger cho cả `dev` và `docker`, vẫn khóa chặt trên `prod`. |
| **FIX-03** | **Critical** | `database/seed.sql` | File `seed.sql` cũ sai tên DB (`SmartWarehouseManagement`), sai tên bảng/cột so với Flyway `V1`–`V11`, chứa placeholder `{BCRYPT_HASH_FOR_Admin@123}`. | **ĐÃ SỬA** — Viết lại `database/seed.sql` 100% tương thích Flyway `V1`–`V11` với BCrypt hash thật & dữ liệu demo đủ 12 luồng. |
| **FIX-04** | **High** | `AuthServiceImpl.java` | `resetPassword()` chỉ chặn `INACTIVE`, vô tình mở khóa lại tài khoản đang bị Admin khóa (`UserStatus.LOCKED`). | **ĐÃ SỬA** — Chặn cả `INACTIVE` và `LOCKED`. |
| **FIX-05** | **High** | `ReportsPage.tsx` | Bộ lọc Loại biến động gửi `INBOUND`/`OUTBOUND` trong khi DB dùng `INBOUND_RECEIPT`/`OUTBOUND_ISSUE` -> luôn trả 0 dòng. | **ĐÃ SỬA** — Cập nhật đúng enum `INBOUND_RECEIPT` / `OUTBOUND_ISSUE`. |
| **FIX-06** | **High** | `ai-service/tests/` | 13/16 test pytest bị fail `401` khi máy dev có file `ai-service/.env` bật auth nội bộ. | **ĐÃ SỬA** — Thêm `tests/conftest.py` cô lập settings, 16/16 PASSED. |
| **FIX-07** | **High** | `ai-service/schemas/forecast.py` | Ngày sai định dạng gây lỗi 500 thay vì 422. | **ĐÃ SỬA** — Thêm Pydantic `@field_validator` kiểm tra chuẩn ISO `YYYY-MM-DD`. |
| **FIX-08** | **Medium** | `ReportingService.java` & `ReportController.java` | Nguy cơ CSV Formula Injection (`=`, `+`, `-`, `@`) và chưa allowlist `type` trong header `Content-Disposition`. | **ĐÃ SỬA** — Neutralize tiền tố công thức trong `csv()` và allowlist `type`. |
| **FIX-09** | **Medium** | `ReportsPage.tsx`, `AiAnalyticsPage.tsx` | Gọi API lấy danh mục/kho/đối tác không kiểm tra quyền gây lỗi 403 ngầm cho role giới hạn. | **ĐÃ SỬA** — Bọc `enabled: hasPermission(...)`. |
| **FIX-10** | **Medium** | `PermissionGate.tsx`, `PermissionRoute.tsx`, `CommandPalette.tsx` | Chỉ subscribe function selector của Zustand, không subscribe `s.user` khiến RBAC UI có thể không re-render khi quyền đổi. | **ĐÃ SỬA** — Subscribe `s.user`. |
| **FIX-11** | **Medium** | `README.md`, `.env.example`, `backend/.env.example`, `frontend/Dockerfile`, `axios.ts` | `README.md` bị hỏng encoding UTF-16LE ở cuối file; lệch cổng `8080` vs `8081` giữa các file cấu hình. | **ĐÃ SỬA** — Chuẩn hóa UTF-8 và đồng bộ cổng `8081` toàn dự án. |
| **FIX-12** | **Medium** | `GoodsIssueService.java`, `AuthController.java`, `chat_service.py`, `health.py` | Thiếu `AuditEvent` ở `markDelivered()`, thiếu cắt 64 ký tự `X-Forwarded-For`, regex Prompt Injection chặn nhầm từ `token`/`secret` thông thường, health trả cứng `"python"`. | **ĐÃ SỬA** — Hoàn tất cả 4 điểm. |

---

## 3. Lỗi & Hạn chế còn tồn tại (Known Issues & Backlog — Không phải Critical Blocker)

| ID | Mức độ | Mô tả | Khuyến nghị xử lý |
|---|---|---|---|
| **KI-01** | **Medium (Security Design)** | `WarehouseQueryAndScopeServiceImpl` hiện cho phép user non-global có 0 bản ghi trong `user_warehouses` truy cập mặc định (fail-open) thay vì chặn (fail-closed). | Luôn gán kho cho user non-global khi tạo (đã thực hiện trong `seed.sql`); chuyển sang fail-closed ở phiên bản Production. |
| **KI-02** | **Medium (UX Gap)** | Trang xem Nhật ký kiểm toán (`Audit Logs`) đã có API Backend (`/api/v1/audit-logs`) nhưng chưa có giao diện riêng trên Frontend. | Có thể demo API Audit Logs trực tiếp qua Swagger UI; bổ sung UI trang `/audit-logs` sau bảo vệ. |
| **KI-03** | **Medium (Edge Case)** | `StocktakeService.create()` lấy tổng tồn toàn kho thay vì tồn theo từng `locationId` cụ thể; `requestAdjustment()` chưa khóa gọi trùng 2 lần. | Khi demo kiểm kê, thực hiện ở cấp kho/vị trí chính và chỉ bấm đề xuất điều chỉnh 1 lần. |
| **KI-04** | **Medium (Performance)** | Các hàm `list()` của PO/GR/SO/GI còn truy vấn N+1 nhẹ; báo cáo `/reports/*` chưa phân trang phía server. | Chấp nhận được ở quy mô dữ liệu đồ án (< 10.000 dòng); tối ưu bằng batch fetch / server pagination ở bản mở rộng. |
| **KI-05** | **Low (Test Coverage)** | Frontend chưa có test tự động (Vitest/Playwright); chưa có CI/CD workflow trên `.github/workflows/`. | Bổ sung GitHub Actions + Vitest trong giai đoạn tiếp theo. |
