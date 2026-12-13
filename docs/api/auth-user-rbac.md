# ISCMS API Contract — Authentication, User & RBAC

- **Base URL:** `http://localhost:8080/api/v1`
- **Authentication:** `Authorization: Bearer <accessToken>`
- **Swagger UI (dev profile):** `http://localhost:8080/swagger-ui.html`

---

## 1. Luồng tích hợp Frontend (`Login -> Refresh -> Logout`)

1. **Login (`POST /auth/login`)** bằng `username` hoặc `email` và `password`.
   - Nhận `accessToken` (JWT HS256, mặc định **15 phút**), `refreshToken` (mặc định **7 ngày**), và thông tin `user` (`roles`, `permissions`).
   - Lưu `accessToken` trong memory (hoặc state) và đính kèm header:
     ```http
     Authorization: Bearer <accessToken>
     ```
2. **Gọi API nghiệp vụ:**
   - Nếu nhận HTTP `401` (`ERR_UNAUTHORIZED` hoặc `ERR_TOKEN_INVALID`), Frontend gọi `POST /auth/refresh` với `refreshToken` hiện tại.
   - Backend sẽ **thu hồi `refreshToken` cũ** và cấp cặp `accessToken` + `refreshToken` mới (token rotation). Frontend **phải cập nhật `refreshToken` mới** ngay lập tức.
   - Nếu `POST /auth/refresh` trả `401` (`ERR_TOKEN_REUSE` hoặc `ERR_TOKEN_INVALID`), xóa phiên đăng nhập trên client và điều hướng về trang Login.
3. **Logout (`POST /auth/logout`):**
   - Gửi kèm `Authorization: Bearer <accessToken>` và body `{ "refreshToken": "..." }` để thu hồi refresh token trên server, sau đó xóa token ở client.

---

## 2. Format Response chuẩn (`ApiResponse<T>`)

### Thành công
```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Operation completed successfully",
  "data": {},
  "errors": [],
  "timestamp": "2026-12-13T07:00:00Z",
  "traceId": "a1b2c3d4e5f60718"
}
```

### Lỗi
```json
{
  "success": false,
  "code": "ERR_VALIDATION",
  "message": "Validation failed",
  "data": null,
  "errors": [
    { "field": "email", "message": "Email must be valid" }
  ],
  "timestamp": "2026-12-13T07:00:00Z",
  "traceId": "a1b2c3d4e5f60718"
}
```

### Bảng mã lỗi ổn định (`ErrorCode`)

| HTTP Status | `code` | Ý nghĩa |
|---|---|---|
| `400` | `ERR_VALIDATION` | Dữ liệu đầu vào không hợp lệ (kèm danh sách `errors[]` theo field) |
| `400` | `ERR_INVALID_REQUEST` | JSON sai cú pháp hoặc kiểu tham số không hợp lệ |
| `401` | `ERR_UNAUTHORIZED` | Thiếu hoặc sai token xác thực |
| `401` | `ERR_INVALID_CREDENTIALS` | Sai username/email hoặc mật khẩu (không tiết lộ tài khoản tồn tại) |
| `401` | `ERR_TOKEN_INVALID` | Token không hợp lệ hoặc đã hết hạn |
| `401` | `ERR_TOKEN_REUSE` | Phát hiện dùng lại refresh token đã thu hồi; toàn bộ phiên đã bị thu hồi |
| `403` | `ERR_FORBIDDEN` | Không có quyền (`permission`) thực hiện thao tác |
| `404` | `ERR_NOT_FOUND` | Không tìm thấy tài nguyên |
| `409` | `ERR_CONFLICT` | Trùng dữ liệu (username, email, role code) hoặc role đang có user sử dụng |
| `409` | `ERR_OPTIMISTIC_LOCK` | Dữ liệu đã được cập nhật bởi thao tác khác (`@Version`) |
| `422` | `ERR_BUSINESS_RULE` | Vi phạm ràng buộc nghiệp vụ (tự khóa mình, xóa/gỡ admin cuối cùng, xóa role hệ thống) |
| `423` | `ERR_ACCOUNT_LOCKED` | Tài khoản bị khóa tạm (5 lần sai trong 15 phút) hoặc bị vô hiệu hóa |
| `500` | `ERR_INTERNAL` | Lỗi hệ thống nội bộ |

---

## 3. Authentication Endpoints (`/api/v1/auth`)

### `POST /api/v1/auth/login`
- **Permission:** Public
- **Request:**
  ```json
  {
    "identifier": "admin",
    "password": "ChangeMe@123"
  }
  ```
- **Response `200`:**
  ```json
  {
    "success": true,
    "code": "SUCCESS",
    "message": "Authenticated successfully",
    "data": {
      "tokenType": "Bearer",
      "accessToken": "<jwt>",
      "expiresInSeconds": 900,
      "refreshToken": "<jwt>",
      "user": {
        "id": 1,
        "username": "admin",
        "email": "admin@iscms.local",
        "fullName": "System Administrator",
        "phone": null,
        "status": "ACTIVE",
        "roles": ["ADMIN"],
        "permissions": ["USER_READ", "USER_CREATE", "USER_UPDATE", "USER_LOCK", "USER_ROLE_ASSIGN", "USER_RESET_PASSWORD", "ROLE_READ", "ROLE_MANAGE", "PERMISSION_READ"]
      }
    },
    "errors": [],
    "timestamp": "2026-12-13T07:00:00Z",
    "traceId": "a1b2c3d4e5f60718"
  }
  ```
- **Lỗi chính:** `400 ERR_VALIDATION`, `401 ERR_INVALID_CREDENTIALS`, `423 ERR_ACCOUNT_LOCKED`.

### `POST /api/v1/auth/refresh`
- **Permission:** Public
- **Request:** `{ "refreshToken": "<jwt>" }`
- **Response `200`:** Tương tự `POST /auth/login` với `accessToken` và `refreshToken` mới.
- **Lỗi chính:** `400 ERR_VALIDATION`, `401 ERR_TOKEN_INVALID`, `401 ERR_TOKEN_REUSE`, `423 ERR_ACCOUNT_LOCKED`.

### `POST /api/v1/auth/logout`
- **Permission:** Authenticated (`Bearer`)
- **Request:** `{ "refreshToken": "<jwt>" }`
- **Response `200`:** `{ "success": true, "code": "SUCCESS", "message": "Logged out successfully", "data": null, ... }`
- **Lỗi chính:** `401 ERR_UNAUTHORIZED`, `403 ERR_FORBIDDEN`.

### `GET /api/v1/auth/me`
- **Permission:** Authenticated (`Bearer`)
- **Response `200`:** Trả `CurrentUserResponse` trong `data`.
- **Lỗi chính:** `401 ERR_UNAUTHORIZED`.

### `POST /api/v1/auth/change-password`
- **Permission:** Authenticated (`Bearer`)
- **Request:**
  ```json
  {
    "currentPassword": "ChangeMe@123",
    "newPassword": "NewPassword@123"
  }
  ```
- **Chính sách mật khẩu:** tối thiểu 8 ký tự, có ít nhất 1 chữ hoa, 1 chữ thường, 1 chữ số.
- **Response `200`:** Thu hồi toàn bộ refresh token cũ của user.
- **Lỗi chính:** `400 ERR_VALIDATION`, `401 ERR_UNAUTHORIZED`, `422 ERR_BUSINESS_RULE`.

---

## 4. User Management Endpoints (`/api/v1/users`)

### `GET /api/v1/users`
- **Permission:** `USER_READ`
- **Query Params:** `keyword` (tìm theo `username`, `email`, `fullName`), `status` (`ACTIVE|INACTIVE|LOCKED`), `roleCode`, `page` (mặc định `0`), `size` (mặc định `20`), `sort` (ví dụ `id,asc`).
- **Response `200`:**
  ```json
  {
    "success": true,
    "code": "SUCCESS",
    "message": "Operation completed successfully",
    "data": {
      "items": [
        {
          "id": 2,
          "username": "wh_staff01",
          "email": "staff01@iscms.local",
          "fullName": "Tran Thi B",
          "phone": "0909876543",
          "status": "ACTIVE",
          "roles": ["WAREHOUSE_STAFF"],
          "createdAt": "2026-12-13T07:00:00Z",
          "updatedAt": "2026-12-13T07:00:00Z",
          "version": 0
        }
      ],
      "page": 0,
      "size": 20,
      "totalElements": 1,
      "totalPages": 1
    },
    "errors": [],
    "timestamp": "2026-12-13T07:00:00Z",
    "traceId": "a1b2c3d4e5f60718"
  }
  ```
- **Lỗi chính:** `401 ERR_UNAUTHORIZED`, `403 ERR_FORBIDDEN`.

### `GET /api/v1/users/{id}`
- **Permission:** `USER_READ`
- **Lỗi chính:** `401`, `403`, `404 ERR_NOT_FOUND`.

### `POST /api/v1/users`
- **Permission:** `USER_CREATE`
- **Request:**
  ```json
  {
    "username": "wh_staff01",
    "email": "staff01@iscms.local",
    "password": "Staff@1234",
    "fullName": "Tran Thi B",
    "phone": "0909876543",
    "roleCodes": ["WAREHOUSE_STAFF"]
  }
  ```
- **Response `201`:** `UserResponse` trong `data`.
- **Lỗi chính:** `400 ERR_VALIDATION`, `401`, `403`, `404 ERR_NOT_FOUND`, `409 ERR_CONFLICT`.

### `PUT /api/v1/users/{id}`
- **Permission:** `USER_UPDATE`
- **Request:** `{ "email": "staff01.new@iscms.local", "fullName": "Tran Thi B", "phone": "0911222333" }`
- **Lỗi chính:** `400`, `401`, `403`, `404`, `409 ERR_CONFLICT`.

### `PATCH /api/v1/users/{id}/status`
- **Permission:** `USER_LOCK`
- **Request:** `{ "status": "INACTIVE" }` (`ACTIVE | INACTIVE | LOCKED`)
- **Lỗi chính:** `400`, `401`, `403`, `404`, `422 ERR_BUSINESS_RULE` (tự khóa mình hoặc khóa/vô hiệu hóa `ADMIN` active cuối cùng).

### `PUT /api/v1/users/{id}/roles`
- **Permission:** `USER_ROLE_ASSIGN`
- **Request:** `{ "roleCodes": ["WAREHOUSE_MANAGER", "VIEWER"] }`
- **Lỗi chính:** `400`, `401`, `403`, `404`, `422 ERR_BUSINESS_RULE` (gỡ `ADMIN` khỏi `ADMIN` active cuối cùng).

### `POST /api/v1/users/{id}/reset-password`
- **Permission:** `USER_RESET_PASSWORD`
- **Request:** `{ "newPassword": "ResetPass@123" }`
- **Response `200`:** Đặt lại mật khẩu và thu hồi toàn bộ refresh token của user đó.
- **Lỗi chính:** `400`, `401`, `403`, `404`.

---

## 5. Role & Permission Endpoints

### `GET /api/v1/roles`
- **Permission:** `ROLE_READ`
- **Response `200`:** Danh sách `RoleResponse`.

### `GET /api/v1/roles/{id}`
- **Permission:** `ROLE_READ`
- **Lỗi chính:** `401`, `403`, `404`.

### `POST /api/v1/roles`
- **Permission:** `ROLE_MANAGE`
- **Request:**
  ```json
  {
    "code": "INVENTORY_AUDITOR",
    "name": "Inventory Auditor",
    "description": "Read-only access to users and roles",
    "permissionCodes": ["USER_READ", "ROLE_READ"]
  }
  ```
- **Response `201`:** `RoleResponse`.
- **Lỗi chính:** `400`, `401`, `403`, `404`, `409 ERR_CONFLICT`.

### `PUT /api/v1/roles/{id}`
- **Permission:** `ROLE_MANAGE`
- **Request:** `{ "name": "Inventory Compliance Auditor", "description": "..." }`
- **Lỗi chính:** `400`, `401`, `403`, `404`.

### `DELETE /api/v1/roles/{id}`
- **Permission:** `ROLE_MANAGE`
- **Lỗi chính:** `401`, `403`, `404`, `409 ERR_CONFLICT` (role đang được gán cho user), `422 ERR_BUSINESS_RULE` (role hệ thống `isSystem = true`).

### `PUT /api/v1/roles/{id}/permissions`
- **Permission:** `ROLE_MANAGE`
- **Request:** `{ "permissionCodes": ["USER_READ", "ROLE_READ", "PERMISSION_READ"] }`
- **Lỗi chính:** `400`, `401`, `403`, `404`, `422 ERR_BUSINESS_RULE` (cấm gỡ permission quản trị cốt lõi khỏi `ADMIN`).

### `GET /api/v1/permissions`
- **Permission:** `PERMISSION_READ`
- **Response `200`:** Danh sách nhóm theo `resource`:
  ```json
  {
    "success": true,
    "code": "SUCCESS",
    "message": "Operation completed successfully",
    "data": [
      {
        "resource": "PERMISSION",
        "permissions": [
          { "id": 9, "code": "PERMISSION_READ", "resource": "PERMISSION", "action": "READ", "description": "View available system permissions" }
        ]
      },
      {
        "resource": "ROLE",
        "permissions": [
          { "id": 7, "code": "ROLE_READ", "resource": "ROLE", "action": "READ", "description": "View roles and assigned permissions" },
          { "id": 8, "code": "ROLE_MANAGE", "resource": "ROLE", "action": "MANAGE", "description": "Create, update, delete roles and assign permissions" }
        ]
      }
    ],
    "errors": [],
    "timestamp": "2026-12-13T07:00:00Z",
    "traceId": "a1b2c3d4e5f60718"
  }
  ```
