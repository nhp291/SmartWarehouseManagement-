import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import {
  AlertTriangle,
  ArrowDownToLine,
  ArrowUpFromLine,
  Boxes,
  Building,
  Flame,
  Hourglass,
  Package,
  RotateCcw,
  ShoppingCart,
  TrendingUp,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { EmptyState } from '@/components/common/EmptyState'
import { ErrorState } from '@/components/common/ErrorState'
import { KpiCardsSkeleton } from '@/components/common/LoadingSkeleton'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { formatCurrency, formatDateTime, formatNumber } from '@/design-system/tokens'
import {
  fetchDashboardSummary,
  fetchInboundOutboundChart,
  fetchSlowMovingProducts,
  fetchTopSellingProducts,
  fetchWarehouseOptions,
} from '@/features/dashboard/api/dashboard.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function DashboardPage() {
  const user = useAuthStore((s) => s.user)
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canViewReports = hasPermission(PERMISSIONS.REPORT_READ)
  const canViewWarehouses = hasPermission(PERMISSIONS.WAREHOUSE_READ)

  const [warehouseId, setWarehouseId] = useState<string>('')
  const [fromDate, setFromDate] = useState<string>('')
  const [toDate, setToDate] = useState<string>('')

  const filterParams = {
    warehouseId: warehouseId ? Number(warehouseId) : undefined,
    fromDate: fromDate || undefined,
    toDate: toDate || undefined,
  }

  const warehousesQuery = useQuery({
    queryKey: ['warehouses', 'options'],
    queryFn: fetchWarehouseOptions,
    enabled: canViewReports && canViewWarehouses,
  })

  const summaryQuery = useQuery({
    queryKey: ['dashboard', 'summary', filterParams],
    queryFn: () => fetchDashboardSummary(filterParams),
    enabled: canViewReports,
  })

  const chartQuery = useQuery({
    queryKey: ['dashboard', 'inbound-outbound-chart', filterParams],
    queryFn: () => fetchInboundOutboundChart(filterParams),
    enabled: canViewReports,
  })

  const topSellingQuery = useQuery({
    queryKey: ['dashboard', 'top-selling', filterParams],
    queryFn: () => fetchTopSellingProducts(filterParams),
    enabled: canViewReports,
  })

  const slowMovingQuery = useQuery({
    queryKey: ['dashboard', 'slow-moving', filterParams.warehouseId],
    queryFn: () => fetchSlowMovingProducts({ warehouseId: filterParams.warehouseId }),
    enabled: canViewReports,
  })

  const summary = summaryQuery.data
  const chartData = chartQuery.data ?? []
  const topSelling = topSellingQuery.data ?? []
  const slowMoving = slowMovingQuery.data ?? []

  const hasFilters = Boolean(warehouseId || fromDate || toDate)

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Xin chào, ${user?.fullName ?? user?.username ?? 'User'}`}
        description="Tổng quan vận hành chuỗi cung ứng, biến động kho và hiệu suất sản phẩm theo thời gian thực."
        actions={
          canViewReports ? (
            <div className="flex flex-wrap items-center gap-2">
              {canViewWarehouses && (
                <div className="w-44">
                  <Select
                    aria-label="Lọc theo kho"
                    value={warehouseId}
                    onChange={(e) => setWarehouseId(e.target.value)}
                  >
                    <option value="">Tất cả kho hàng</option>
                    {(warehousesQuery.data ?? []).map((w) => (
                      <option key={w.id} value={w.id}>
                        {w.code} — {w.name}
                      </option>
                    ))}
                  </Select>
                </div>
              )}
              <Input
                type="date"
                aria-label="Từ ngày"
                value={fromDate}
                onChange={(e) => setFromDate(e.target.value)}
                className="w-36"
              />
              <Input
                type="date"
                aria-label="Đến ngày"
                value={toDate}
                onChange={(e) => setToDate(e.target.value)}
                className="w-36"
              />
              {hasFilters && (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setWarehouseId('')
                    setFromDate('')
                    setToDate('')
                  }}
                >
                  <RotateCcw className="size-3.5" />
                  Đặt lại
                </Button>
              )}
            </div>
          ) : undefined
        }
      />

      {!canViewReports ? (
        <Card>
          <CardHeader>
            <CardTitle>Không gian làm việc của bạn</CardTitle>
            <CardDescription>
              Vai trò hiện tại ({user?.roles.join(', ')}) không có quyền xem dashboard báo cáo tổng hợp (`REPORT_READ`). Truy cập các phân hệ nghiệp vụ được cấp quyền bên dưới hoặc ở Sidebar.
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            <Link
              to="/profile"
              className="rounded-lg border px-3 py-1.5 text-sm font-medium hover:bg-muted"
            >
              Hồ sơ & Cài đặt
            </Link>
            {hasPermission(PERMISSIONS.INVENTORY_READ) && (
              <Link
                to="/inventory"
                className="rounded-lg border px-3 py-1.5 text-sm font-medium hover:bg-muted"
              >
                Tồn kho
              </Link>
            )}
            {hasPermission(PERMISSIONS.NOTIFICATION_READ) && (
              <Link
                to="/notifications"
                className="rounded-lg border px-3 py-1.5 text-sm font-medium hover:bg-muted"
              >
                Thông báo
              </Link>
            )}
          </CardContent>
        </Card>
      ) : summaryQuery.isLoading ? (
        <KpiCardsSkeleton count={4} />
      ) : summaryQuery.error ? (
        <ErrorState
          message={normalizeApiError(summaryQuery.error).message}
          code={normalizeApiError(summaryQuery.error).code}
          onRetry={() => {
            void summaryQuery.refetch()
            void chartQuery.refetch()
          }}
        />
      ) : summary ? (
        <>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-2">
                <CardDescription>Giá trị tồn kho</CardDescription>
                <div className="flex size-8 items-center justify-center rounded-lg bg-primary/10 text-primary">
                  <Boxes className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tracking-tight tabular-nums">
                  {formatCurrency(summary.totalInventoryValue)}
                </p>
                <p className="mt-1 text-xs text-muted-foreground tabular-nums">
                  {formatNumber(summary.totalProducts)} sản phẩm · {formatNumber(summary.totalWarehouses)} kho hoạt động
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-2">
                <CardDescription>Cảnh báo tồn kho</CardDescription>
                <div className="flex size-8 items-center justify-center rounded-lg bg-warning/15 text-warning">
                  <AlertTriangle className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tracking-tight tabular-nums">
                  {formatNumber(summary.lowStockProducts + summary.outOfStockProducts)}
                </p>
                <p className="mt-1 text-xs text-muted-foreground tabular-nums">
                  {summary.lowStockProducts} sắp hết · {summary.outOfStockProducts} hết hàng
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-2">
                <CardDescription>Đơn mua / Đơn bán</CardDescription>
                <div className="flex size-8 items-center justify-center rounded-lg bg-info/10 text-info">
                  <ShoppingCart className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <p className="text-2xl font-semibold tracking-tight tabular-nums">
                  {formatNumber(summary.totalPurchaseOrders)} / {formatNumber(summary.totalSalesOrders)}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Tổng Purchase Orders / Sales Orders
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between pb-2">
                <CardDescription>Tổng nhập / Tổng xuất</CardDescription>
                <div className="flex size-8 items-center justify-center rounded-lg bg-success/10 text-success">
                  <TrendingUp className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <div className="flex items-center gap-3 text-lg font-semibold tabular-nums">
                  <span className="inline-flex items-center gap-1 text-success">
                    <ArrowDownToLine className="size-4" />
                    {formatNumber(summary.totalInboundQuantity)}
                  </span>
                  <span className="text-muted-foreground">/</span>
                  <span className="inline-flex items-center gap-1 text-primary">
                    <ArrowUpFromLine className="size-4" />
                    {formatNumber(summary.totalOutboundQuantity)}
                  </span>
                </div>
                <p className="mt-1 text-xs text-muted-foreground">
                  Sản lượng luân chuyển ghi nhận từ sổ kho
                </p>
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <Card className="lg:col-span-2">
              <CardHeader>
                <CardTitle>Biểu đồ Nhập / Xuất kho</CardTitle>
                <CardDescription>
                  Biến động số lượng nhập kho và xuất kho theo ngày
                </CardDescription>
              </CardHeader>
              <CardContent className="h-72">
                {chartQuery.isLoading ? (
                  <Skeleton className="h-full w-full rounded-lg" />
                ) : chartData.length === 0 ? (
                  <EmptyState
                    icon={<Package className="size-5" />}
                    title="Chưa có dữ liệu biến động kho"
                    description="Khi có phiếu nhập hoặc xuất kho được xác nhận, biểu đồ sẽ tự động hiển thị."
                    className="h-full py-6"
                  />
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={chartData} margin={{ top: 8, right: 12, left: 0, bottom: 0 }}>
                      <CartesianGrid strokeDasharray="3 3" className="stroke-border" />
                      <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                      <YAxis tick={{ fontSize: 12 }} />
                      <Tooltip />
                      <Area
                        type="monotone"
                        dataKey="inboundQuantity"
                        name="Nhập kho"
                        stroke="var(--chart-2)"
                        fill="var(--chart-2)"
                        fillOpacity={0.18}
                        strokeWidth={2}
                      />
                      <Area
                        type="monotone"
                        dataKey="outboundQuantity"
                        name="Xuất kho"
                        stroke="var(--chart-1)"
                        fill="var(--chart-1)"
                        fillOpacity={0.18}
                        strokeWidth={2}
                      />
                    </AreaChart>
                  </ResponsiveContainer>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>Hoạt động gần đây</CardTitle>
                <CardDescription>Nhật ký giao dịch mới nhất</CardDescription>
              </CardHeader>
              <CardContent>
                {summary.recentActivities.length === 0 ? (
                  <EmptyState
                    icon={<Building className="size-5" />}
                    title="Chưa có hoạt động"
                    description="Chưa phát sinh giao dịch nghiệp vụ nào."
                    className="py-8"
                  />
                ) : (
                  <div className="space-y-3">
                    {summary.recentActivities.slice(0, 6).map((item, idx) => (
                      <div
                        key={`${item.code}-${idx}`}
                        className="border-b pb-2.5 last:border-0 last:pb-0"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-mono text-xs font-semibold text-foreground">
                            {item.code}
                          </span>
                          <StatusBadge status={item.source} tone="info" />
                        </div>
                        <p className="mt-0.5 truncate text-xs text-muted-foreground">
                          {item.description}
                        </p>
                        <p className="text-[11px] text-muted-foreground/80">
                          {item.actor} · {formatDateTime(item.occurredAt)}
                        </p>
                      </div>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader className="flex flex-row items-center justify-between">
                <div>
                  <CardTitle className="flex items-center gap-2">
                    <Flame className="size-4 text-primary" />
                    Top sản phẩm bán chạy
                  </CardTitle>
                  <CardDescription>Theo sản lượng xuất bán đã xác nhận</CardDescription>
                </div>
              </CardHeader>
              <CardContent className="h-64">
                {topSellingQuery.isLoading ? (
                  <Skeleton className="h-full w-full rounded-lg" />
                ) : topSelling.length === 0 ? (
                  <EmptyState
                    title="Chưa có dữ liệu xuất bán"
                    description="Hoàn tất phiếu xuất kho để thống kê sản phẩm bán chạy."
                    className="h-full py-6"
                  />
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={topSelling} layout="vertical" margin={{ left: 10, right: 16 }}>
                      <CartesianGrid strokeDasharray="3 3" className="stroke-border" />
                      <XAxis type="number" tick={{ fontSize: 12 }} />
                      <YAxis dataKey="sku" type="category" width={92} tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar
                        dataKey="quantity"
                        name="Số lượng xuất"
                        fill="var(--chart-1)"
                        radius={[0, 6, 6, 0]}
                      />
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2">
                  <Hourglass className="size-4 text-warning" />
                  Hàng tồn kho chậm luân chuyển (≥ 30 ngày)
                </CardTitle>
                <CardDescription>
                  Sản phẩm còn tồn nhưng chưa phát sinh xuất bán gần đây
                </CardDescription>
              </CardHeader>
              <CardContent>
                {slowMovingQuery.isLoading ? (
                  <Skeleton className="h-52 w-full rounded-lg" />
                ) : slowMoving.length === 0 ? (
                  <EmptyState
                    title="Không có hàng tồn chậm luân chuyển"
                    description="Tồn kho đang luân chuyển ổn định trong 30 ngày qua."
                    className="py-8"
                  />
                ) : (
                  <div className="space-y-2.5">
                    {slowMoving.map((item) => (
                      <div
                        key={item.productId}
                        className="flex items-center justify-between gap-3 rounded-lg border px-3 py-2 text-sm"
                      >
                        <div className="min-w-0">
                          <p className="truncate font-medium text-foreground">
                            {item.productName}
                          </p>
                          <p className="font-mono text-xs text-muted-foreground">
                            {item.sku}
                          </p>
                        </div>
                        <div className="text-right shrink-0 tabular-nums">
                          <p className="font-semibold text-foreground">
                            {formatNumber(item.quantity)} tồn
                          </p>
                          <p className="text-xs text-muted-foreground">
                            {formatCurrency(item.amount)}
                          </p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          </div>
        </>
      ) : null}
    </div>
  )
}
