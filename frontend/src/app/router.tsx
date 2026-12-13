import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { TableSkeleton } from '@/components/common/LoadingSkeleton'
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

const UsersPage = lazy(() =>
  import('@/features/users/pages/UsersPage').then((m) => ({ default: m.UsersPage })),
)
const RolesPage = lazy(() =>
  import('@/features/roles/pages/RolesPage').then((m) => ({ default: m.RolesPage })),
)
const NotificationsPage = lazy(() =>
  import('@/features/notifications/pages/NotificationsPage').then((m) => ({
    default: m.NotificationsPage,
  })),
)
const ProfilePage = lazy(() =>
  import('@/features/profile/pages/ProfilePage').then((m) => ({ default: m.ProfilePage })),
)
const ProductsPage = lazy(() =>
  import('@/features/masterdata/pages/ProductsPage').then((m) => ({ default: m.ProductsPage })),
)
const CategoriesPage = lazy(() =>
  import('@/features/masterdata/pages/CategoriesPage').then((m) => ({ default: m.CategoriesPage })),
)
const SuppliersPage = lazy(() =>
  import('@/features/partners/pages/SuppliersPage').then((m) => ({ default: m.SuppliersPage })),
)
const CustomersPage = lazy(() =>
  import('@/features/partners/pages/CustomersPage').then((m) => ({ default: m.CustomersPage })),
)
const WarehousesPage = lazy(() =>
  import('@/features/warehouses/pages/WarehousesPage').then((m) => ({ default: m.WarehousesPage })),
)
const InventoryPage = lazy(() =>
  import('@/features/inventory/pages/InventoryPage').then((m) => ({ default: m.InventoryPage })),
)

function LazyRoute({ children }: { children: React.ReactNode }) {
  return <Suspense fallback={<TableSkeleton rows={6} columns={4} />}>{children}</Suspense>
}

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
                <LazyRoute>
                  <UsersPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.ROLE_READ]} />}>
            <Route
              path="/roles"
              element={
                <LazyRoute>
                  <RolesPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.PRODUCT_READ]} />}>
            <Route
              path="/products"
              element={
                <LazyRoute>
                  <ProductsPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.CATEGORY_READ]} />}>
            <Route
              path="/categories"
              element={
                <LazyRoute>
                  <CategoriesPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.SUPPLIER_READ]} />}>
            <Route
              path="/suppliers"
              element={
                <LazyRoute>
                  <SuppliersPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.CUSTOMER_READ]} />}>
            <Route
              path="/customers"
              element={
                <LazyRoute>
                  <CustomersPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.WAREHOUSE_READ]} />}>
            <Route
              path="/warehouses"
              element={
                <LazyRoute>
                  <WarehousesPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route element={<PermissionRoute permissions={[PERMISSIONS.INVENTORY_READ]} />}>
            <Route
              path="/inventory"
              element={
                <LazyRoute>
                  <InventoryPage />
                </LazyRoute>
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
                <LazyRoute>
                  <NotificationsPage />
                </LazyRoute>
              }
            />
          </Route>

          <Route
            path="/profile"
            element={
              <LazyRoute>
                <ProfilePage />
              </LazyRoute>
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
