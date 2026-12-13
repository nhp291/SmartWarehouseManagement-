import { useQuery } from '@tanstack/react-query'
import {
  AlertTriangle,
  ArrowDownToLine,
  ArrowUpFromLine,
  Boxes,
  Building,
  Package,
  ShoppingCart,
  TrendingUp,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import {
  Area,
  AreaChart,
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
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { formatCurrency, formatDateTime, formatNumber } from '@/design-system/tokens'
import { apiClient, normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import type { ApiResponse } from '@/types/api'

interface RecentActivityItem {
  source: string
  code: string
  description: string
  actor: string
  occurredAt: string
}

interface DashboardSummary {
  totalProducts: number
  totalWarehouses: number
  totalInventoryValue: number
  totalPurchaseOrders: number
  totalSalesOrders: number
  lowStockProducts: number
  outOfStockProducts: number
  totalInboundQuantity: number
  totalOutboundQuantity: number
  recentActivities: RecentActivityItem[]
}

interface ChartPoint {
  date: string
  inboundQuantity: number
  outboundQuantity: number
}

export function DashboardPage() {
  const user = useAuthStore((s) => s.user)
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canViewReports = hasPermission(PERMISSIONS.REPORT_READ)

  const summaryQuery = useQuery({
    queryKey: ['dashboard', 'summary'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<DashboardSummary>>('/dashboard/summary')
      return res.data.data
    },
    enabled: canViewReports,
  })

  const chartQuery = useQuery({
    queryKey: ['dashboard', 'inbound-outbound-chart'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<ChartPoint[]>>(
        '/dashboard/inbound-outbound-chart',
      )
      return res.data.data
    },
    enabled: canViewReports,
  })

  const summary = summaryQuery.data
  const chartData = chartQuery.data ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title={`Xin chào, ${user?.fullName ?? user?.username ?? 'User'}`}
        description="Tổng quan vận hành chuỗi cung ứng, tồn kho và luồng nhập xuất thực tế."
      />

      {!canViewReports ? (
        <Card>
          <CardHeader>
            <CardTitle>Không gian làm việc của bạn</CardTitle>
            <CardDescription>
              Vai trò hiện tại ({user?.roles.join(', ')}) không có quyền xem thống kê tổng hợp. Hãy truy cập các chức năng nghiệp vụ ở thanh điều hướng bên trái.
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
                Xem tồn kho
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
                  {formatNumber(summary.totalProducts)} sản phẩm · {formatNumber(summary.totalWarehouses)} kho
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
                  Tổng số Purchase & Sales Orders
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
                <CardDescription>
                  Nhật ký giao dịch mới nhất trong hệ thống
                </CardDescription>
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
                        className="flex items-start justify-between gap-2 border-b pb-2.5 last:border-0 last:pb-0"
                      >
                        <div className="min-w-0 space-y-0.5">
                          <div className="flex items-center gap-2">
                            <span className="font-mono text-xs font-semibold text-foreground">
                              {item.code}
                            </span>
                            <StatusBadge status={item.source} tone="info" />
                          </div>
                          <p className="truncate text-xs text-muted-foreground">
                            {item.description}
                          </p>
                          <p className="text-[11px] text-muted-foreground/80">
                            {item.actor} · {formatDateTime(item.occurredAt)}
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
