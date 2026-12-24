# Hướng dẫn Sử dụng Hệ thống (User Manual) — ISCMS

Tài liệu này hướng dẫn thao tác chi tiết trên giao diện Web ISCMS theo từng vai trò nghiệp vụ.

---

## 1. Đăng nhập & Bảo mật tài khoản
1. Truy cập `http://localhost:3000` (Docker) hoặc `http://localhost:5173` (Local Dev).
2. Nhập **Tên đăng nhập** và **Mật khẩu**, bấm **Đăng nhập**.
3. Thanh điều hướng bên trái (Sidebar) và Command Palette (`Ctrl+K`) chỉ hiển thị các chức năng phù hợp với quyền RBAC của tài khoản.
4. Vào mục **Hồ sơ & Cài đặt** (`/profile`) để:
   - Cập nhật họ tên, số điện thoại.
   - Đổi mật khẩu (hệ thống tự thu hồi toàn bộ phiên cũ).
   - Xem **Phiên đăng nhập đang hoạt động** và thu hồi phiên lạ hoặc đăng xuất tất cả thiết bị.
   - Tra cứu **Lịch sử đăng nhập** cá nhân.

---

## 2. Quản trị Hệ thống (`ADMIN`)
- **Quản lý Người dùng (`/users`)**: Tạo tài khoản mới, gán vai trò, khóa/mở khóa tài khoản, đặt lại mật khẩu.
- **Quản lý Vai trò & Phân quyền (`/roles`)**: Xem 7 vai trò chuẩn hóa, tạo vai trò tùy chỉnh, bật/tắt chi tiết từng quyền theo nhóm module.
- **Phạm vi Kho (`/warehouses`)**: Bấm biểu tượng gán nhân sự kho để giới hạn nhân viên (`WAREHOUSE_STAFF`, `INVENTORY_CLERK`...) chỉ được thao tác trên kho được chỉ định.

---

## 3. Quản lý Danh mục & Đối tác (`ADMIN`, `MANAGER`, `PURCHASING_STAFF`, `SALES_STAFF`)
- **Danh mục & Đơn vị tính (`/categories`)**: Chuyển đổi 2 tab Danh mục và Đơn vị tính để thêm/sửa/xóa.
- **Sản phẩm (`/products`)**: Tạo mới SKU, thiết lập giá nhập, giá bán, **mức tồn tối thiểu (`min_stock_level`)** và bật **Theo dõi hạn sử dụng (`track_expiry`)** cho hàng hóa cần xuất theo FEFO.
- **Nhà cung cấp (`/suppliers`)** & **Khách hàng (`/customers`)**: Quản lý thông tin liên hệ và bấm xem lịch sử Đơn mua / Phiếu nhập / Đơn bán gắn với đối tác.

---

## 4. Quy trình Mua hàng & Nhập kho (PO -> Approval -> Goods Receipt)
1. **Tạo & Gửi PO (`PURCHASING_STAFF`)**:
   - Vào **Đơn mua hàng (`/purchases`)** -> Bấm **Tạo đơn mua**.
   - Chọn Nhà cung cấp, Kho nhập, thêm dòng sản phẩm & đơn giá -> Lưu (`DRAFT`).
   - Bấm **Gửi duyệt** -> Trạng thái chuyển `PENDING_APPROVAL` và gửi thông báo tới `MANAGER`.
2. **Phê duyệt PO (`MANAGER` / `ADMIN` — khác người tạo)**:
   - Mở danh sách PO chờ duyệt -> Bấm **Phê duyệt** (hoặc **Từ chối** kèm lý do).
   - *Lưu ý Maker-Checker*: Nếu người tạo cố tự duyệt sẽ bị hệ thống từ chối (`403/400`).
3. **Nhập kho (`WAREHOUSE_STAFF` / `WAREHOUSE_MANAGER`)**:
   - Vào **Phiếu nhập kho (`/receipts`)** -> Bấm **Tạo phiếu nhập** -> Chọn PO đã `APPROVED`.
   - Nhập số lượng thực nhận, số lô (`lot_number`), hạn sử dụng (`expiry_date`) nếu cần -> Lưu.
   - `WAREHOUSE_MANAGER` bấm **Xác nhận nhập kho** -> Tồn kho `on_hand` tăng ngay lập tức, giá vốn bình quân được tính lại và ghi sổ cái `INBOUND_RECEIPT`.

---

## 5. Quy trình Bán hàng & Xuất kho (SO -> Approval -> Goods Issue)
1. **Tạo & Gửi SO (`SALES_STAFF`)**:
   - Vào **Đơn bán hàng (`/sales`)** -> Tạo đơn chọn Khách hàng, Kho xuất, sản phẩm & số lượng -> **Gửi duyệt**.
   - Hệ thống kiểm tra tồn khả dụng (`available = on_hand - reserved`).
2. **Phê duyệt SO (`MANAGER`)**:
   - Duyệt đơn -> Hệ thống tự động **giữ chỗ tồn kho (`reserved`) theo nguyên tắc FEFO** (lô hết hạn sớm nhất được giữ trước).
3. **Xuất kho & Giao hàng (`WAREHOUSE_MANAGER` / `WAREHOUSE_STAFF`)**:
   - Vào **Phiếu xuất kho (`/issues`)** -> Tạo phiếu từ SO đã duyệt -> **Xác nhận xuất kho** (trừ `on_hand` & `reserved`, ghi sổ cái `OUTBOUND_ISSUE`).
   - Khi giao thành công -> Bấm **Đánh dấu đã giao** (`DELIVERED`).

---

## 6. Kiểm kê, Điều chỉnh & Chuyển kho
- **Kiểm kê (`/stocktakes`)**: Tạo phiên kiểm kê (`DRAFT`) -> **Bắt đầu** (`IN_PROGRESS`) -> Nhập số lượng đếm thực tế & lý do chênh lệch -> **Hoàn tất** (`COMPLETED`) -> Bấm **Tạo phiếu điều chỉnh** nếu có chênh lệch.
- **Điều chỉnh tồn (`/adjustments`)**: Gửi duyệt -> `MANAGER`/`WAREHOUSE_MANAGER` duyệt (Maker-Checker) -> **Xác nhận** để cập nhật sổ cái `ADJUSTMENT_IN` / `ADJUSTMENT_OUT`.
- **Chuyển kho (`/transfers`)**: Tạo phiếu chọn Kho nguồn -> Kho đích -> Gửi duyệt -> Duyệt -> **Xuất chuyển kho** (`IN_TRANSIT`) -> Kho đích bấm **Xác nhận nhận hàng** (`RECEIVED`).

---

## 7. AI Phân tích & Trợ lý AI (`/ai`)
- **Tổng quan (Overview)**: Xem số lượng cảnh báo mở, gợi ý nhập hàng gần nhất, trạng thái kết nối AI Service.
- **Dự báo nhu cầu (Forecast)**: Chọn sản phẩm, kho và khung thời gian **7 / 14 / 30 ngày** -> Bấm **Chạy dự báo** để xem biểu đồ đường (lịch sử vs dự báo + khoảng tin cậy) và chỉ số đánh giá MAE/RMSE/WAPE.
- **Gợi ý nhập hàng (Reorder)**: Hệ thống tự tính nhu cầu dự kiến + tồn an toàn, **trừ đi lượng hàng đang trên đường về (Incoming PO)** để đề xuất số lượng cần đặt mà không bị đặt trùng.
- **Cảnh báo bất thường (Alerts)**: Quét tự động các lỗi tồn kho (`OUT_OF_STOCK`, `LOW_STOCK`, `OVERSTOCK`, `SLOW_MOVING`, `DEMAND_SPIKE`, `ABNORMAL_MOVEMENT`) và cập nhật trạng thái xử lý (`ACKNOWLEDGED` / `RESOLVED` / `DISMISSED`).
- **Trợ lý AI (Assistant)**: Đặt câu hỏi bằng tiếng Việt (VD: *"Sản phẩm nào đang tồn thấp?"*, *"Tổng quan đơn mua chờ duyệt?"*). Câu trả lời luôn dựa trên số liệu thực tế trong phạm vi quyền RBAC của bạn.

---

## 8. Dashboard & Báo cáo (`/dashboard`, `/reports`)
- **Dashboard**: Theo dõi KPI tổng quan, biểu đồ Nhập–Xuất, Top sản phẩm bán chạy, Sản phẩm bán chậm (có bộ lọc theo kho & khoảng ngày).
- **Báo cáo (`/reports`)**: 5 tab báo cáo (Tồn kho, Biến động kho, Mua hàng, Bán hàng, Hiệu suất Nhà cung cấp). Bấm **Xuất CSV** để tải file UTF-8 mở trực tiếp trên Excel.
