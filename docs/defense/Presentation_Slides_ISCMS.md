# Dàn ý Slide Bảo vệ Đồ án Công nghệ Phần mềm (UTE) — ISCMS

**Thời lượng trình bày slide**: 8–10 phút (kết hợp Demo trực tiếp 10–15 phút)  
**Tổng số slide đề xuất**: 14 slides  

---

### Slide 1: Trang bìa
- **Tên đề tài**: ISCMS — Hệ thống Quản lý Chuỗi cung ứng & Kho Thông minh tích hợp AI
- **Môn học**: Công nghệ phần mềm — Đại học Sư phạm Kỹ thuật TP.HCM (HCMUTE)
- **Giảng viên hướng dẫn / Nhóm thực hiện / Năm học 2026**

### Slide 2: Bối cảnh & Đặt vấn đề
- Doanh nghiệp vừa và nhỏ quản lý kho bằng Excel/giấy dễ sai lệch tồn kho, không kiểm soát được hạn sử dụng (FEFO), thiếu kiểm soát phê duyệt chéo (Maker-Checker).
- Quyết định nhập hàng dựa vào cảm tính dẫn đến thiếu hàng (stockout) hoặc tồn đọng vốn (overstock).
- **Mục tiêu ISCMS**: Số hóa khép kín quy trình Mua -> Nhập -> Lưu kho/Kiểm kê -> Bán -> Xuất kết hợp AI dự báo & gợi ý nhập hàng an toàn theo phân quyền RBAC.

### Slide 3: Phạm vi & 7 Vai trò RBAC Chuẩn hóa
- Hiển thị bảng 7 vai trò (`ADMIN`, `MANAGER`, `WAREHOUSE_MANAGER`, `WAREHOUSE_STAFF`, `PURCHASING_STAFF`, `SALES_STAFF`, `INVENTORY_CLERK`) + ~75 permissions chi tiết + phân vùng phạm vi kho (`user_warehouses`).

### Slide 4: Kiến trúc Tổng thể Hệ thống (Component Architecture)
- Chèn sơ đồ Component từ `docs/uml/UML_ISCMS.md`.
- Nhấn mạnh 3 điểm mạnh kiến trúc:
  1. **Backend Modular Monolith** (Spring Boot 3.3.6 / Java 21) kiểm chứng ranh giới module tự động bằng **ArchUnit**.
  2. **Stateless AI Microservice** (Python 3.12 / FastAPI) — **Zero DB Write**, chỉ nhận dữ liệu đã lọc RBAC từ Backend qua `X-Internal-API-Key`.
  3. **Frontend SPA** (React 19 + TypeScript + Vite 8 + Tailwind CSS 4 + TanStack Query + Zustand).

### Slide 5: Thiết kế Cơ sở dữ liệu & Quản lý Migration
- Chèn sơ đồ ERD tổng quan từ `docs/erd/ERD_ISCMS.md`.
- **11 bản Flyway Migration (`V1`–`V11`)** với `hibernate.ddl-auto: validate`.
- Sổ cái tồn kho bất biến (`stock_movements`) có khóa chống trùng lặp (`uk_stock_movements_idempotency`) + Pessimistic Locking trên `stock_balances`.

### Slide 6: Luồng Nghiệp vụ Cốt lõi 1 — Mua hàng, Maker-Checker & Nhập kho
- Chèn Sequence Diagram PO -> Approval -> Goods Receipt.
- Nêu bật: Người tạo PO không được tự duyệt (`MakerCheckerValidator`), hỗ trợ nhập nhiều đợt (partial receipt), tự động tính lại giá vốn bình quân gia quyền.

### Slide 7: Luồng Nghiệp vụ Cốt lõi 2 — Bán hàng, Giữ chỗ FEFO & Xuất kho
- Chèn Sequence Diagram SO -> FEFO Reserve -> Goods Issue.
- Nêu bật: Tự động giữ chỗ `quantity_reserved` ưu tiên lô sắp hết hạn trước (FEFO), trừ tồn & ghi sổ cái nguyên tử trong 1 transaction.

### Slide 8: Kiểm kê, Điều chỉnh tồn & Chuyển kho nội bộ
- Chèn Activity Diagram Stocktake -> Variance -> Adjustment -> Confirm.
- Chuyển kho 2 giai đoạn qua trạng thái `IN_TRANSIT` bảo toàn số liệu toàn hệ thống.

### Slide 9: Kiến trúc AI Service & Thuật toán Machine Learning
- **Forecasting (7/14/30 ngày)**: Tự động đánh giá holdout temporal (MAE/RMSE/WAPE) chọn mô hình tốt nhất (Moving Average, Linear Trend, Ridge/Seasonal).
- **Smart Reorder**: Tính tồn an toàn + **trừ lượng hàng đang về từ PO đã duyệt** để tránh đặt trùng.
- **Anomaly Detection**: Phát hiện 6 nhóm bất thường (`OUT_OF_STOCK`, `LOW_STOCK`, `OVERSTOCK`, `SLOW_MOVING`, `DEMAND_SPIKE`, `ABNORMAL_MOVEMENT`).
- **AI Assistant**: Grounding tiếng Việt theo RBAC + chống Prompt Injection + Deterministic Fallback không phụ thuộc API trả phí.

### Slide 10: Bảo mật & Kiểm soát Truy cập (Security Highlights)
- JWT HS256 (Access 15m + Refresh 7d SHA-256 rotation + reuse detection).
- Khóa brute-force (5 lần sai / 15 phút), BCrypt cost 10, bảo vệ CSV Formula Injection, kiểm toán `audit_logs` kèm `trace_id`.

### Slide 11: Kết quả Kiểm thử & Đảm bảo Chất lượng (QA)
- Backend: 56 test cases (Unit + Integration + Concurrency + ArchUnit).
- AI Service: 16/16 Pytest PASSED.
- Frontend: TypeScript 0 lỗi, Vite Production Build thành công trong 1.2s.
- Đóng gói hoàn chỉnh với **Docker Compose** (4 containers + healthchecks).

### Slide 12: Demo Trực tiếp Hệ thống (Live Demo — 12 kịch bản)
- Liệt kê ngắn gọn 12 bước sẽ demo trực tiếp (theo `docs/defense/Demo_Script_ISCMS.md`).

### Slide 13: Đánh giá Kết quả, Hạn chế & Hướng phát triển
- **Đạt được**: Hoàn thiện đầy đủ chuỗi nghiệp vụ lõi, RBAC, AI Service độc lập, Docker Compose, tài liệu kỹ thuật.
- **Hạn chế trung thực**: Chưa có giao diện Frontend riêng cho Audit Logs (đã có API/Swagger), chưa có email SMTP thật cho quên mật khẩu ở môi trường production, cần bổ sung test E2E Playwright & CI/CD.
- **Hướng phát triển**: Tích hợp quét mã vạch/QR mobile, cảnh báo email/Telegram realtime, tối ưu phân trang báo cáo lớn.

### Slide 14: Cảm ơn & Hỏi đáp (Q&A)
- QR/Link repository & Swagger API.

---

## Phụ lục: Câu hỏi Hội đồng Dự kiến & Hướng Trả lời

1. **Hội đồng**: *Tại sao tách AI Service sang Python mà không viết thẳng trong Spring Boot?*  
   **Trả lời**: Python có hệ sinh thái ML mạnh (`scikit-learn`, `pandas`, `numpy`). Tách thành service stateless không có quyền ghi DB giúp đảm bảo tính toàn vẹn sổ cái tồn kho (Java chịu trách nhiệm ACID & RBAC), đồng thời dễ nâng cấp mô hình ML hoặc scale độc lập mà không ảnh hưởng lõi giao dịch.
2. **Hội đồng**: *Làm sao đảm bảo tồn kho không bị âm khi 2 nhân viên xuất kho cùng lúc?*  
   **Trả lời**: `InventoryTransactionServiceImpl` sử dụng `PESSIMISTIC_WRITE` lock trên bảng `stock_balances` trong cùng `@Transactional`, kết hợp kiểm tra `available = on_hand - reserved` và ràng buộc idempotency `uk_stock_movements_idempotency` (đã có integration test concurrency trong `backend/src/test`).
3. **Hội đồng**: *Nếu AI Assistant bị người dùng tấn công Prompt Injection đòi xem dữ liệu kho khác hoặc mật khẩu thì sao?*  
   **Trả lời**: Có 2 lớp phòng thủ: (1) Backend chỉ truy vấn và gửi sang AI đúng dữ liệu thuộc `allowed_scopes` và `warehouse_scope` của user đó — AI vật lý không hề nhận được dữ liệu ngoài quyền; (2) `chat_service.py` có bộ lọc `_INJECTION_PATTERNS` chặn và trả về `REJECTED_INJECTION` ngay lập tức.
