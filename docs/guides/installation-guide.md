# Hướng dẫn Cài đặt & Triển khai (Installation Guide) — ISCMS

Tài liệu này hướng dẫn cài đặt hệ thống **ISCMS** trên môi trường mới theo 2 phương án: **Docker Compose** (khuyến nghị khi chấm bài / demo) và **Local Development** (khi phát triển / debug).

---

## 1. Yêu cầu môi trường (Prerequisites)

### Phương án A — Docker Compose (Nhanh nhất)
- **Docker Desktop** (Engine 24+ & Docker Compose v2)
- RAM tối thiểu: **4 GB** trống (khuyến nghị 8 GB)
- Các cổng trống: `3000` (Frontend), `8081` (Backend), `8000` (AI Service), `3306` (MySQL)

### Phương án B — Cài đặt cục bộ (Local Dev)
- **Java JDK 21** (Eclipse Temurin / OpenJDK 21) & **Apache Maven 3.9+**
- **Node.js 20+ / 24+** & **npm 10+**
- **Python 3.12+** (`venv`, `pip`)
- **MySQL Server 8.0**

---

## 2. Triển khai trên môi trường mới bằng Docker Compose

### Bước 1: Clone mã nguồn & tạo cấu hình `.env`
```powershell
git clone <repository-url>
cd SmartWarehouseManagement
Copy-Item .env.example .env
```
*(Tùy chọn)* Mở `.env` để đổi mật khẩu `ADMIN_PASSWORD`, `JWT_SECRET`, `AI_INTERNAL_API_KEY` hoặc cấu hình `LLM_PROVIDER=openai` + `LLM_API_KEY` nếu muốn bật LLM ngoài (mặc định `LLM_PROVIDER=none` dùng chế độ Deterministic Fallback vẫn hoạt động đầy đủ không cần API key).

### Bước 2: Build và khởi chạy 4 container
```powershell
docker compose up --build -d
```

### Bước 3: Kiểm tra trạng thái sức khỏe (Health Check)
```powershell
docker compose ps
```
Đợi cả 4 service (`iscms-mysql`, `iscms-ai-service`, `iscms-backend`, `iscms-frontend`) chuyển sang trạng thái `Up (healthy)`.

Kiểm tra nhanh bằng trình duyệt hoặc PowerShell:
```powershell
Invoke-RestMethod http://localhost:8081/api/v1/health/ecosystem
Invoke-RestMethod http://localhost:8000/api/v1/health
```
- **Giao diện Web**: http://localhost:3000
- **Swagger UI**: http://localhost:8081/swagger-ui.html

### Bước 4: Nạp dữ liệu mẫu demo (Tùy chọn cho buổi bảo vệ)
Chạy sau khi `iscms-backend` đã khởi chạy xong và Flyway `V1`–`V11` đã hoàn tất:
```powershell
Get-Content database\seed.sql | docker exec -i iscms-mysql mysql -u iscms_user -piscms_dev_password iscms_db
```
Danh sách tài khoản demo sau khi nạp `seed.sql` (mật khẩu mặc định `Admin@123`):
- `admin` (`ADMIN`) — do Backend tự khởi tạo theo `ADMIN_PASSWORD` trong `.env`
- `manager` (`MANAGER`)
- `wh_manager` (`WAREHOUSE_MANAGER`)
- `wh_staff` (`WAREHOUSE_STAFF` — giới hạn phạm vi `WH-HCM`)
- `purchasing` (`PURCHASING_STAFF`)
- `sales` (`SALES_STAFF`)
- `inventory` (`INVENTORY_CLERK` — giới hạn phạm vi `WH-HCM`)

---

## 3. Cài đặt & chạy cục bộ (Local Development)

### 3.1 Khởi tạo MySQL
Chạy script khởi tạo schema `iscms_db` và `iscms_test`:
```powershell
mysql -u root -p < database/init/01-init.sql
```

### 3.2 Cấu hình và chạy AI Service (Port 8000)
```powershell
cd ai-service
Copy-Item .env.example .env
python -m venv .venv
.\.venv\Scripts\pip.exe install -r requirements.txt
.\.venv\Scripts\uvicorn.exe app.main:app --reload --port 8000
```

### 3.3 Cấu hình và chạy Backend (Port 8081)
```powershell
cd backend
Copy-Item .env.example .env
# Đảm bảo AI_INTERNAL_API_KEY khớp với ai-service/.env
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```
Flyway sẽ tự động chạy `V1`–`V11` và `AdminBootstrapRunner` tự tạo tài khoản `admin`.

### 3.4 Cấu hình và chạy Frontend (Port 5173)
```powershell
cd frontend
Copy-Item .env.example .env
npm install
npm run dev
```
Truy cập http://localhost:5173.

---

## 4. Xử lý sự cố thường gặp (Troubleshooting)

| Sự cố | Nguyên nhân | Cách khắc phục |
|---|---|---|
| Backend dừng ngay với lỗi `JWT_SECRET must be at least 32 bytes` | Biến `JWT_SECRET` ngắn hơn 32 ký tự | Đặt chuỗi >= 32 ký tự trong `.env`. |
| Backend dừng với lỗi `ADMIN_PASSWORD environment variable must be provided` | DB trống và chưa truyền `ADMIN_PASSWORD` | Đặt `ADMIN_PASSWORD` trong `.env` (Docker Compose đã có mặc định `Admin@123`). |
| AI Service trả `401 Unauthorized` | Lệch `AI_INTERNAL_API_KEY` giữa Backend và AI Service | Đồng bộ cùng giá trị `AI_INTERNAL_API_KEY` ở cả hai service. |
| Frontend bị lỗi CORS khi gọi API | `CORS_ALLOWED_ORIGINS` thiếu URL của Frontend | Thêm `http://localhost:5173,http://localhost:3000` vào `CORS_ALLOWED_ORIGINS`. |
| `seed.sql` báo lỗi bảng chưa tồn tại | Chạy `seed.sql` trước khi Backend chạy Flyway | Khởi động Backend trước, đợi `Started BackendApplication`, sau đó mới nạp `seed.sql`. |

---

## 5. Checklist Bảo mật trước khi lên Production
- [ ] Thay đổi toàn bộ mật khẩu mặc định (`ADMIN_PASSWORD`, `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`).
- [ ] Sinh `JWT_SECRET` ngẫu nhiên >= 64 ký tự và `AI_INTERNAL_API_KEY` ngẫu nhiên.
- [ ] Chạy Backend với `SPRING_PROFILES_ACTIVE=prod` (tự động tắt Swagger UI và ẩn `resetToken`).
- [ ] Bật HTTPS/TLS tại Reverse Proxy (Nginx/Traefik) và giới hạn `CORS_ALLOWED_ORIGINS` đúng domain thật.
