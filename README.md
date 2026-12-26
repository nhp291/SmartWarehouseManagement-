# ISCMS — Intelligent Supply Chain & Smart Warehouse Management System

> Hệ thống Quản lý Chuỗi cung ứng & Kho thông minh tích hợp AI dự báo nhu cầu, gợi ý nhập hàng, phát hiện bất thường và trợ lý phân tích dữ liệu theo phân quyền RBAC.

---

## 1. Kiến trúc tổng quan

ISCMS được thiết kế theo mô hình **Modular Monolith** (Backend Spring Boot) kết hợp **Stateless AI Microservice** (Python FastAPI) và **SPA Frontend** (React 19 + TypeScript):

| Thành phần | Công nghệ | Cổng mặc định | Vai trò |
|---|---|---|---|
| **Backend API** | Java 21, Spring Boot 3.3.6, Spring Security, JPA, Flyway, OpenAPI 3 | `8081` (host) / `8080` (Docker internal) | Nghiệp vụ chuỗi cung ứng, RBAC 7 vai trò, sổ cái tồn kho, Maker-Checker, Audit Log |
| **Frontend Web** | React 19, TypeScript, Vite 8, Tailwind CSS 4, TanStack Query, Zustand, Recharts | `5173` (dev) / `3000` (Docker) | Giao diện quản trị, biểu đồ phân tích, phân quyền route & nút thao tác |
| **AI Service** | Python 3.12+, FastAPI, Pandas, NumPy, Scikit-learn | `8000` | Dự báo nhu cầu (7/14/30 ngày), gợi ý nhập hàng, phát hiện bất thường, AI Assistant (không kết nối DB trực tiếp) |
| **Database** | MySQL 8.0 (`utf8mb4_unicode_ci`) | `3306` | Lưu trữ toàn bộ dữ liệu nghiệp vụ, quản lý schema qua Flyway `V1`–`V11` |

---

## 2. Cấu trúc thư mục

```text
SmartWarehouseManagement/
├── backend/            # Spring Boot 3.3.6 Modular Monolith + Flyway V1-V11 + 56 tests
├── frontend/           # React 19 + TypeScript + Vite 8 + Tailwind CSS 4
├── ai-service/         # Python 3.12+ FastAPI ML/AI Service + 16 pytest tests
├── database/
│   ├── init/           # Khởi tạo schema iscms_db & iscms_test cho MySQL container
│   └── seed.sql        # Dữ liệu mẫu demo tương thích Flyway V1-V11
├── docs/               # Bộ tài liệu đồ án (SRS, UML, ERD, API, QA, User Manual, Slides, Demo)
├── docker-compose.yml  # Triển khai đồng bộ 4 container (mysql, ai-service, backend, frontend)
└── .env.example        # Mẫu biến môi trường dùng chung cho Local & Docker
```

---

## 3. Chạy nhanh bằng Docker Compose (Khuyến nghị)

```powershell
# 1. Tạo file .env từ mẫu
Copy-Item .env.example .env

# 2. Build và khởi chạy toàn bộ hệ thống (MySQL + AI Service + Backend + Frontend)
docker compose up --build -d

# 3. Kiểm tra trạng thái container
docker compose ps
```

Sau khi các container ở trạng thái `healthy`:
- **Frontend UI**: http://localhost:3000
- **Backend Swagger UI**: http://localhost:8081/swagger-ui.html
- **Backend Health**: http://localhost:8081/api/v1/health/ecosystem
- **AI Service Health**: http://localhost:8000/api/v1/health
- **Tài khoản Admin mặc định**: `admin` / giá trị `ADMIN_PASSWORD` trong `.env` (mặc định Docker: `Admin@123`).

### Nạp dữ liệu mẫu demo (Tùy chọn)
Sau khi Backend khởi chạy xong Flyway `V1`–`V11`:
```powershell
Get-Content database\seed.sql | docker exec -i iscms-mysql mysql -u iscms_user -piscms_dev_password iscms_db
```

---

## 4. Chạy cục bộ (Local Development)

Xem chi tiết tại [Installation Guide](docs/guides/installation-guide.md). Tóm tắt lệnh nhanh:

- **Backend**:
  ```powershell
  cd backend
  mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
  ```
- **AI Service**:
  ```powershell
  cd ai-service
  .\.venv\Scripts\uvicorn.exe app.main:app --reload --port 8000
  ```
- **Frontend**:
  ```powershell
  cd frontend
  npm install
  npm run dev
  ```

---

## 5. Kiểm thử (Testing)

| Module | Lệnh chạy kiểm thử |
|---|---|
| **Backend (JUnit 5 + Integration + ArchUnit)** | `cd backend && mvn test` |
| **AI Service (Pytest)** | `cd ai-service && .\.venv\Scripts\pytest.exe -v` |
| **Frontend (TypeScript + Vite Build + Lint)** | `cd frontend && npm run build && npm run lint` |

---

## 6. Danh mục tài liệu đồ án (`docs/`)

- **Đặc tả yêu cầu (SRS)**: [docs/srs/SRS_ISCMS.md](docs/srs/SRS_ISCMS.md)
- **Thiết kế UML (Use Case, Sequence, Activity, Component, Deployment)**: [docs/uml/UML_ISCMS.md](docs/uml/UML_ISCMS.md)
- **Thiết kế Cơ sở dữ liệu & ERD**: [docs/erd/ERD_ISCMS.md](docs/erd/ERD_ISCMS.md)
- **Tài liệu API**: [docs/api/iscms-backend-api.md](docs/api/iscms-backend-api.md), [docs/api/auth-user-rbac.md](docs/api/auth-user-rbac.md), [docs/api/ai-module.md](docs/api/ai-module.md)
- **Báo cáo kiểm thử (Test Report)**: [docs/qa/Test_Report_ISCMS.md](docs/qa/Test_Report_ISCMS.md)
- **Hướng dẫn cài đặt (Installation Guide)**: [docs/guides/installation-guide.md](docs/guides/installation-guide.md)
- **Hướng dẫn sử dụng (User Manual)**: [docs/guides/user-manual.md](docs/guides/user-manual.md)
- **Nội dung Slide bảo vệ**: [docs/defense/Presentation_Slides_ISCMS.md](docs/defense/Presentation_Slides_ISCMS.md)
- **Kịch bản Demo (10–15 phút)**: [docs/defense/Demo_Script_ISCMS.md](docs/defense/Demo_Script_ISCMS.md)
- **Báo cáo Nghiệm thu & Checklist**: [docs/qa/Acceptance_Report_ISCMS.md](docs/qa/Acceptance_Report_ISCMS.md)
