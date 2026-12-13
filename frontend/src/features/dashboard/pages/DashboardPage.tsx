import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import {
  AlertTriangle,
  ArrowDownToLine,
  ArrowRight,
  ArrowUpFromLine,
  Boxes,
  Building,
  Flame,
  Hourglass,
  Package,
  RotateCcw,
  ShoppingCart,
  Sparkles,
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
import { StatusBadge } from '@/components/common/StatusBadge'
import { Badge } from '@/components/ui/badge'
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

interface TooltipEntry {
  name?: string
  value?: number | string
  color?: string
}

function CustomChartTooltip({
  active,
  payload,
  label,
}: {
  active?: boolean
  payload?: readonly TooltipEntry[]
  label?: string
}) {
  if (!active || !payload?.length) return null
  return (
    <div className="rounded-xl border border-border/80 bg-popover/95 px-3 py-2 text-xs shadow-xl backdrop-blur-md">
      <p className="mb-1.5 font-semibold text-foreground">{label}</p>
      <div className="space-y-1">
        {payload.map((entry, idx) => (
          <div key={`${entry.name ?? idx}`} className="flex items-center justify-between gap-4">
            <span className="flex items-center gap-1.5 text-muted-foreground">
              <span
                className="size-2 rounded-full"
                style={{ backgroundColor: entry.color }}
              />
              {entry.name}
            </span>
            <span className="font-semibold text-foreground tabular-nums">
              {formatNumber(Number(entry.value ?? 0))}
            </span>
          </div>
        ))}
      </div>
    </div>
  )
}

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

  const totalAlerts = (summary?.lowStockProducts ?? 0) + (summary?.outOfStockProducts ?? 0)
  const healthyRatio =
    summary && summary.totalProducts > 0
      ? Math.max(
          0,
          Math.min(100, Math.round(((summary.totalProducts - totalAlerts) / summary.totalProducts) * 100)),
        )
      : 100

  return (
    <div className="space-y-6">
      {/* Executive Command Header */}
      <div className="relative overflow-hidden rounded-2xl border border-border/80 bg-gradient-to-br from-primary/[0.08] via-card to-info/[0.06] p-5 shadow-[0_1px_2px_rgba(15,23,42,0.03),0_12px_32px_-16px_rgba(15,23,42,0.08)] sm:p-6 dark:border-white/[0.08] dark:from-primary/[0.14] dark:via-card dark:to-info/[0.08] dark:shadow-none">
        <div className="pointer-events-none absolute -top-16 -right-12 size-56 rounded-full bg-primary/10 blur-3xl" />

        <div className="relative flex flex-col gap-5 lg:flex-row lg:items-end lg:justify-between">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full border border-primary/25 bg-primary/10 px-2.5 py-0.5 text-[11px] font-semibold tracking-wide text-primary">
                <span className="size-1.5 rounded-full bg-primary" />
                OPERATIONS COMMAND
              </span>
              {user?.roles.map((role) => (
                <Badge key={role} variant="outline" className="font-mono text-[10px]">
                  {role}
                </Badge>
              ))}
            </div>
            <h1 className="font-heading text-2xl font-bold tracking-tight text-foreground sm:text-3xl">
              Xin chào, {user?.fullName ?? user?.username ?? 'User'}
            </h1>
            <p className="max-w-2xl text-sm text-muted-foreground">
              Theo dõi biến động tồn kho, luân chuyển nhập xuất và hiệu suất chuỗi cung ứng theo thời gian thực.
            </p>

            <div className="flex flex-wrap items-center gap-2 pt-1">
              {hasPermission(PERMISSIONS.PURCHASE_READ) && (
                <Link
                  to="/purchases"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-border/80 bg-background/80 px-3 py-1.5 text-xs font-medium text-foreground shadow-2xs transition-colors hover:border-primary/40 hover:text-primary"
                >
                  Đơn mua hàng
                  <ArrowRight className="size-3" />
                </Link>
              )}
              {hasPermission(PERMISSIONS.SALES_READ) && (
                <Link
                  to="/sales"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-border/80 bg-background/80 px-3 py-1.5 text-xs font-medium text-foreground shadow-2xs transition-colors hover:border-primary/40 hover:text-primary"
                >
                  Đơn bán hàng
                  <ArrowRight className="size-3" />
                </Link>
              )}
              {hasPermission(PERMISSIONS.INVENTORY_READ) && (
                <Link
                  to="/inventory"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-border/80 bg-background/80 px-3 py-1.5 text-xs font-medium text-foreground shadow-2xs transition-colors hover:border-primary/40 hover:text-primary"
                >
                  Sổ cái tồn kho
                  <ArrowRight className="size-3" />
                </Link>
              )}
              {(hasPermission(PERMISSIONS.AI_FORECAST_READ) ||
                hasPermission(PERMISSIONS.AI_ASSISTANT_ASK)) && (
                <Link
                  to="/ai"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-primary/30 bg-primary/10 px-3 py-1.5 text-xs font-semibold text-primary transition-colors hover:bg-primary/15"
                >
                  <Sparkles className="size-3.5" />
                  AI Analytics
                </Link>
              )}
            </div>
          </div>

          {canViewReports && (
            <div className="flex flex-wrap items-center gap-2 rounded-xl border border-border/70 bg-background/80 p-2 backdrop-blur-sm">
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
                  variant="ghost"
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
          )}
        </div>
      </div>

      {!canViewReports ? (
        <Card>
          <CardHeader>
            <CardTitle>Không gian làm việc của bạn</CardTitle>
            <CardDescription>
              Vai trò hiện tại ({user?.roles.join(', ')}) không có quyền xem dashboard báo cáo tổng hợp (`REPORT_READ`). Truy cập nhanh các phân hệ được cấp quyền bên trên hoặc trên Sidebar.
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            <Link
              to="/profile"
              className="rounded-lg border px-3 py-1.5 text-sm font-medium hover:bg-muted"
            >
              Hồ sơ & Cài đặt
            </Link>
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
          {/* 4 Metric Cards with Top Accent Line & Rich Visual Context */}
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Card className="relative pt-0">
              <div className="h-1 w-full bg-gradient-to-r from-primary via-primary/70 to-info" />
              <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
                <CardDescription className="text-xs font-semibold tracking-wide uppercase">
                  Giá trị tồn kho
                </CardDescription>
                <div className="flex size-9 items-center justify-center rounded-xl bg-primary/10 text-primary ring-1 ring-primary/20">
                  <Boxes className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <p className="font-heading text-2xl font-bold tracking-tight tabular-nums">
                  {formatCurrency(summary.totalInventoryValue)}
                </p>
                <div className="mt-2 flex items-center gap-2 text-xs text-muted-foreground tabular-nums">
                  <span className="rounded bg-muted px-1.5 py-0.5 font-medium text-foreground">
                    {formatNumber(summary.totalProducts)} SKU
                  </span>
                  <span>·</span>
                  <span>{formatNumber(summary.totalWarehouses)} kho hoạt động</span>
                </div>
              </CardContent>
            </Card>

            <Card className="relative pt-0">
              <div className="h-1 w-full bg-gradient-to-r from-warning to-destructive" />
              <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
                <CardDescription className="text-xs font-semibold tracking-wide uppercase">
                  Sức khỏe tồn kho
                </CardDescription>
                <div className="flex size-9 items-center justify-center rounded-xl bg-warning/15 text-warning ring-1 ring-warning/25">
                  <AlertTriangle className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <div className="flex items-baseline justify-between">
                  <p className="font-heading text-2xl font-bold tracking-tight tabular-nums">
                    {formatNumber(totalAlerts)}{' '}
                    <span className="text-sm font-medium text-muted-foreground">cảnh báo</span>
                  </p>
                  <span className="font-mono text-xs font-semibold text-success">
                    {healthyRatio}% an toàn
                  </span>
                </div>
                <div className="mt-2.5 h-1.5 w-full overflow-hidden rounded-full bg-muted">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-success to-primary transition-all"
                    style={{ width: `${healthyRatio}%` }}
                  />
                </div>
                <p className="mt-1.5 text-xs text-muted-foreground tabular-nums">
                  {summary.lowStockProducts} dưới mức tối thiểu · {summary.outOfStockProducts} hết hàng
                </p>
              </CardContent>
            </Card>

            <Card className="relative pt-0">
              <div className="h-1 w-full bg-gradient-to-r from-info to-primary" />
              <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
                <CardDescription className="text-xs font-semibold tracking-wide uppercase">
                  Đơn mua / Đơn bán
                </CardDescription>
                <div className="flex size-9 items-center justify-center rounded-xl bg-info/10 text-info ring-1 ring-info/25">
                  <ShoppingCart className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <p className="font-heading text-2xl font-bold tracking-tight tabular-nums">
                  {formatNumber(summary.totalPurchaseOrders)}{' '}
                  <span className="text-muted-foreground/50">/</span>{' '}
                  {formatNumber(summary.totalSalesOrders)}
                </p>
                <div className="mt-2 flex items-center gap-2 text-xs text-muted-foreground">
                  <span className="rounded bg-info/10 px-1.5 py-0.5 font-medium text-info">
                    PO
                  </span>
                  <span>Mua hàng</span>
                  <span>·</span>
                  <span className="rounded bg-primary/10 px-1.5 py-0.5 font-medium text-primary">
                    SO
                  </span>
                  <span>Bán hàng</span>
                </div>
              </CardContent>
            </Card>

            <Card className="relative pt-0">
              <div className="h-1 w-full bg-gradient-to-r from-success to-chart-1" />
              <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
                <CardDescription className="text-xs font-semibold tracking-wide uppercase">
                  Lưu lượng nhập / xuất
                </CardDescription>
                <div className="flex size-9 items-center justify-center rounded-xl bg-success/10 text-success ring-1 ring-success/25">
                  <TrendingUp className="size-4" />
                </div>
              </CardHeader>
              <CardContent>
                <div className="flex items-center gap-3 text-xl font-bold tabular-nums">
                  <span className="inline-flex items-center gap-1 text-success">
                    <ArrowDownToLine className="size-4" />
                    {formatNumber(summary.totalInboundQuantity)}
                  </span>
                  <span className="text-muted-foreground/40">/</span>
                  <span className="inline-flex items-center gap-1 text-primary">
                    <ArrowUpFromLine className="size-4" />
                    {formatNumber(summary.totalOutboundQuantity)}
                  </span>
                </div>
                <p className="mt-2 text-xs text-muted-foreground">
                  Tổng sản lượng ghi nhận từ sổ cái kho
                </p>
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <Card className="lg:col-span-2">
              <CardHeader className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <CardTitle className="font-bold">Biểu đồ Nhập / Xuất kho</CardTitle>
                  <CardDescription>
                    Biến động sản lượng nhập kho và xuất kho theo ngày
                  </CardDescription>
                </div>
                <div className="flex items-center gap-3 text-xs font-medium">
                  <span className="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1">
                    <span className="size-2 rounded-full bg-chart-2" />
                    Nhập kho
                  </span>
                  <span className="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1">
                    <span className="size-2 rounded-full bg-chart-1" />
                    Xuất kho
                  </span>
                </div>
              </CardHeader>
              <CardContent className="h-72">
                {chartQuery.isLoading ? (
                  <Skeleton className="h-full w-full rounded-xl" />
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
                      <defs>
                        <linearGradient id="inboundGrad" x1="0" y1="0" x2="0" y2="1">
                          <stop offset="5%" stopColor="var(--chart-2)" stopOpacity={0.35} />
                          <stop offset="95%" stopColor="var(--chart-2)" stopOpacity={0.02} />
                        </linearGradient>
                        <linearGradient id="outboundGrad" x1="0" y1="0" x2="0" y2="1">
                          <stop offset="5%" stopColor="var(--chart-1)" stopOpacity={0.35} />
                          <stop offset="95%" stopColor="var(--chart-1)" stopOpacity={0.02} />
                        </linearGradient>
                      </defs>
                      <CartesianGrid strokeDasharray="3 3" vertical={false} className="stroke-border/70" />
                      <XAxis dataKey="date" tick={{ fontSize: 11 }} axisLine={false} tickLine={false} />
                      <YAxis tick={{ fontSize: 11 }} axisLine={false} tickLine={false} />
                      <Tooltip content={<CustomChartTooltip />} />
                      <Area
                        type="monotone"
                        dataKey="inboundQuantity"
                        name="Nhập kho"
                        stroke="var(--chart-2)"
                        fill="url(#inboundGrad)"
                        strokeWidth={2.2}
                      />
                      <Area
                        type="monotone"
                        dataKey="outboundQuantity"
                        name="Xuất kho"
                        stroke="var(--chart-1)"
                        fill="url(#outboundGrad)"
                        strokeWidth={2.2}
                      />
                    </AreaChart>
                  </ResponsiveContainer>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="flex flex-row items-center justify-between">
                <div>
                  <CardTitle className="font-bold">Hoạt động gần đây</CardTitle>
                  <CardDescription>Dòng thời gian giao dịch kho</CardDescription>
                </div>
                <span className="rounded-md bg-muted px-2 py-0.5 font-mono text-[10px] font-semibold text-muted-foreground">
                  LIVE LEDGER
                </span>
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
                  <div className="relative space-y-3 before:absolute before:top-2 before:bottom-2 before:left-[7px] before:w-px before:bg-border">
                    {summary.recentActivities.slice(0, 6).map((item, idx) => (
                      <div key={`${item.code}-${idx}`} className="relative pl-5">
                        <span className="absolute top-1.5 left-1 size-2 rounded-full bg-primary ring-4 ring-card" />
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-mono text-xs font-semibold text-foreground">
                            {item.code}
                          </span>
                          <StatusBadge status={item.source} tone="info" />
                        </div>
                        <p className="mt-0.5 truncate text-xs text-muted-foreground">
                          {item.description}
                        </p>
                        <p className="text-[11px] text-muted-foreground/75">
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
                  <CardTitle className="flex items-center gap-2 font-bold">
                    <Flame className="size-4 text-primary" />
                    Top sản phẩm bán chạy
                  </CardTitle>
                  <CardDescription>Theo sản lượng xuất bán đã xác nhận</CardDescription>
                </div>
              </CardHeader>
              <CardContent className="h-64">
                {topSellingQuery.isLoading ? (
                  <Skeleton className="h-full w-full rounded-xl" />
                ) : topSelling.length === 0 ? (
                  <EmptyState
                    title="Chưa có dữ liệu xuất bán"
                    description="Hoàn tất phiếu xuất kho để thống kê sản phẩm bán chạy."
                    className="h-full py-6"
                  />
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={topSelling} layout="vertical" margin={{ left: 10, right: 16 }}>
                      <CartesianGrid strokeDasharray="3 3" horizontal={false} className="stroke-border/70" />
                      <XAxis type="number" tick={{ fontSize: 11 }} axisLine={false} tickLine={false} />
                      <YAxis
                        dataKey="sku"
                        type="category"
                        width={92}
                        tick={{ fontSize: 11 }}
                        axisLine={false}
                        tickLine={false}
                      />
                      <Tooltip content={<CustomChartTooltip />} />
                      <Bar
                        dataKey="quantity"
                        name="Số lượng xuất"
                        fill="var(--chart-1)"
                        radius={[0, 8, 8, 0]}
                      />
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2 font-bold">
                  <Hourglass className="size-4 text-warning" />
                  Hàng tồn kho chậm luân chuyển (≥ 30 ngày)
                </CardTitle>
                <CardDescription>
                  Sản phẩm còn tồn nhưng chưa phát sinh xuất bán gần đây
                </CardDescription>
              </CardHeader>
              <CardContent>
                {slowMovingQuery.isLoading ? (
                  <Skeleton className="h-52 w-full rounded-xl" />
                ) : slowMoving.length === 0 ? (
                  <EmptyState
                    title="Không có hàng tồn chậm luân chuyển"
                    description="Tồn kho đang luân chuyển ổn định trong 30 ngày qua."
                    className="py-8"
                  />
                ) : (
                  <div className="space-y-2">
                    {slowMoving.map((item, idx) => (
                      <div
                        key={item.productId}
                        className="flex items-center justify-between gap-3 rounded-xl border border-border/70 bg-muted/25 px-3.5 py-2.5 text-sm transition-colors hover:bg-muted/45"
                      >
                        <div className="flex min-w-0 items-center gap-3">
                          <span className="flex size-6 shrink-0 items-center justify-center rounded-md bg-warning/15 font-mono text-[11px] font-bold text-warning">
                            {idx + 1}
                          </span>
                          <div className="min-w-0">
                            <p className="truncate font-medium text-foreground">
                              {item.productName}
                            </p>
                            <p className="font-mono text-xs text-muted-foreground">
                              {item.sku}
                            </p>
                          </div>
                        </div>
                        <div className="shrink-0 text-right tabular-nums">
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
