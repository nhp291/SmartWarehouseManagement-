import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell'
import { PermissionRoute } from '@/features/auth/components/PermissionRoute'
import { ProtectedRoute } from '@/features/auth/components/ProtectedRoute'
import { ForbiddenPage } from '@/features/auth/pages/ForbiddenPage'
import { ForgotPasswordPage } from '@/features/auth/pages/ForgotPasswordPage'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { NotFoundPage } from '@/features/auth/pages/NotFoundPage'
import { ResetPasswordPage } from '@/features/auth/pages/ResetPasswordPage'
import { DashboardPage } from '@/features/dashboard/pages/DashboardPage'
import { PERMISSIONS } from '@/lib/permissions'
import { ModulePlaceholderPage } from '@/pages/ModulePlaceholderPage'

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/reset-password" element={<ResetPasswordPage />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<AppShell />}>
          <Route index element={<Navigate to="/dashboard" replace />} />
          <Route path="/dashboard" element={<DashboardPage />} />

          <Route element={<PermissionRoute permissions={[PERMISSIONS.USER_READ]} />}>
            <Route
              path="/users"
              element={
                <ModulePlaceholderPage
                  title="Quản lý người dùng"
                  description="Tạo tài khoản, cập nhật trạng thái, gán vai trò và đặt lại mật khẩu."
                  endpointHint="/api/v1/users"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.ROLE_READ]} />}>
            <Route
              path="/roles"
              element={
                <ModulePlaceholderPage
                  title="Vai trò & Phân quyền"
                  description="Quản lý 7 vai trò hệ thống, custom roles và ma trận quyền RBAC."
                  endpointHint="/api/v1/roles & /api/v1/permissions"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.PRODUCT_READ]} />}>
            <Route
              path="/products"
              element={
                <ModulePlaceholderPage
                  title="Quản lý sản phẩm"
                  description="Danh mục SKU, giá nhập/bán, mức tồn tối thiểu và trạng thái kinh doanh."
                  endpointHint="/api/v1/products"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.CATEGORY_READ]} />}>
            <Route
              path="/categories"
              element={
                <ModulePlaceholderPage
                  title="Danh mục & Đơn vị tính"
                  description="Quản lý danh mục sản phẩm và đơn vị đo lường."
                  endpointHint="/api/v1/categories & /api/v1/units"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.SUPPLIER_READ]} />}>
            <Route
              path="/suppliers"
              element={
                <ModulePlaceholderPage
                  title="Nhà cung cấp"
                  description="Thông tin nhà cung cấp và lịch sử mua/nhập hàng."
                  endpointHint="/api/v1/suppliers"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.CUSTOMER_READ]} />}>
            <Route
              path="/customers"
              element={
                <ModulePlaceholderPage
                  title="Khách hàng"
                  description="Quản lý khách hàng nghiệp vụ và lịch sử đơn bán."
                  endpointHint="/api/v1/customers"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.WAREHOUSE_READ]} />}>
            <Route
              path="/warehouses"
              element={
                <ModulePlaceholderPage
                  title="Quản lý kho & Vị trí"
                  description="Kho hàng, vị trí lưu trữ (Bin/Zone) và phân quyền nhân viên theo kho."
                  endpointHint="/api/v1/warehouses"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.INVENTORY_READ]} />}>
            <Route
              path="/inventory"
              element={
                <ModulePlaceholderPage
                  title="Quản lý tồn kho"
                  description="Theo dõi số dư khả dụng, hàng giữ chỗ, sắp hết hạn và sổ cái biến động kho."
                  endpointHint="/api/v1/inventory"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.PURCHASE_READ]} />}>
            <Route
              path="/purchases"
              element={
                <ModulePlaceholderPage
                  title="Đơn mua hàng (PO)"
                  description="Tạo, gửi duyệt, phê duyệt/từ chối và theo dõi tiến độ nhập hàng."
                  endpointHint="/api/v1/purchases"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.RECEIPT_READ]} />}>
            <Route
              path="/receipts"
              element={
                <ModulePlaceholderPage
                  title="Phiếu nhập kho (GR)"
                  description="Kiểm đếm hàng hóa từ đơn mua và xác nhận tăng tồn kho."
                  endpointHint="/api/v1/receipts"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.SALES_READ]} />}>
            <Route
              path="/sales"
              element={
                <ModulePlaceholderPage
                  title="Đơn bán hàng (SO)"
                  description="Lập đơn bán, kiểm tra khả dụng và duyệt giữ tồn kho."
                  endpointHint="/api/v1/sales"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.ISSUE_READ]} />}>
            <Route
              path="/issues"
              element={
                <ModulePlaceholderPage
                  title="Phiếu xuất kho (GI)"
                  description="Chuẩn bị hàng, xác nhận xuất kho và cập nhật giao vận."
                  endpointHint="/api/v1/issues"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.STOCKTAKE_READ]} />}>
            <Route
              path="/stocktakes"
              element={
                <ModulePlaceholderPage
                  title="Kiểm kê kho"
                  description="Lập đợt kiểm kê, ghi nhận số đếm thực tế và chênh lệch."
                  endpointHint="/api/v1/stocktakes"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.ADJUSTMENT_READ]} />}>
            <Route
              path="/adjustments"
              element={
                <ModulePlaceholderPage
                  title="Điều chỉnh tồn kho"
                  description="Đề xuất điều chỉnh tăng/giảm, phê duyệt maker-checker và ghi nhận biến động."
                  endpointHint="/api/v1/adjustments"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.TRANSFER_READ]} />}>
            <Route
              path="/transfers"
              element={
                <ModulePlaceholderPage
                  title="Điều chuyển kho"
                  description="Luân chuyển hàng hóa giữa các kho và theo dõi hàng đang đi đường."
                  endpointHint="/api/v1/transfers"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.REPORT_READ]} />}>
            <Route
              path="/reports"
              element={
                <ModulePlaceholderPage
                  title="Báo cáo vận hành"
                  description="Báo cáo tồn kho, nhập xuất, hiệu suất nhà cung cấp và xuất CSV."
                  endpointHint="/api/v1/reports"
                />
              }
            />
          </Route>

          <Route
            element={
              <PermissionRoute
                permissions={[
                  PERMISSIONS.AI_FORECAST_READ,
                  PERMISSIONS.AI_REORDER_READ,
                  PERMISSIONS.AI_ANOMALY_READ,
                  PERMISSIONS.AI_ASSISTANT_ASK,
                ]}
              />
            }
          >
            <Route
              path="/ai"
              element={
                <ModulePlaceholderPage
                  title="AI Analytics & Assistant"
                  description="Dự báo nhu cầu 7/14/30 ngày, gợi ý đặt hàng, phát hiện bất thường và trợ lý AI."
                  endpointHint="/api/v1/ai"
                />
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.NOTIFICATION_READ]} />}>
            <Route
              path="/notifications"
              element={
                <ModulePlaceholderPage
                  title="Trung tâm thông báo"
                  description="Theo dõi thông báo phê duyệt, tồn kho thấp và nhập xuất kho."
                  endpointHint="/api/v1/notifications"
                />
              }
            />
          </Route>

          <Route
            path="/profile"
            element={
              <ModulePlaceholderPage
                title="Hồ sơ cá nhân & Cài đặt"
                description="Cập nhật thông tin cá nhân, đổi mật khẩu và quản lý phiên đăng nhập."
                endpointHint="/api/v1/auth/me & /api/v1/auth/sessions"
              />
            }
          />

          <Route path="/403" element={<ForbiddenPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  )
}
