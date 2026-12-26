import { useQuery } from '@tanstack/react-query'
import {
  Activity,
  AlertTriangle,
  ArrowRight,
  Clock,
  PackageMinus,
  PackagePlus,
  Sparkles,
  TrendingUp,
} from 'lucide-react'
import { EmptyState } from '@/components/common/EmptyState'
import { ErrorState } from '@/components/common/ErrorState'
import { KpiCardsSkeleton } from '@/components/common/LoadingSkeleton'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { formatDateTime, formatNumber } from '@/design-system/tokens'
import { normalizeApiError } from '@/lib/axios'
import { fetchAiOverviewApi, fetchExecutiveBriefingApi } from '../api/ai.api'

interface AiOverviewPanelProps {
  onNavigateTab: (tab: string) => void
  canViewAlerts: boolean
  canViewReorder: boolean
  canViewForecast: boolean
}

export function AiOverviewPanel({
  onNavigateTab,
  canViewAlerts,
  canViewReorder,
  canViewForecast,
}: AiOverviewPanelProps) {
  const overviewQuery = useQuery({
    queryKey: ['ai', 'overview'],
    queryFn: fetchAiOverviewApi,
  })

  const briefingQuery = useQuery({
    queryKey: ['ai', 'briefing'],
    queryFn: fetchExecutiveBriefingApi,
    staleTime: 60_000,
  })

  if (overviewQuery.isLoading) {
    return <KpiCardsSkeleton count={4} />
  }

  if (overviewQuery.error) {
    return (
      <ErrorState
        message={normalizeApiError(overviewQuery.error).message}
        code={normalizeApiError(overviewQuery.error).code}
        onRetry={() => overviewQuery.refetch()}
      />
    )
  }

  const data = overviewQuery.data
  if (!data) return null

  const breakdownEntries = Object.entries(data.alertBreakdownByType)

  return (
    <div className="space-y-4">
      {briefingQuery.data && (
        <Card className="border-primary/25 bg-gradient-to-r from-primary/5 via-background to-indigo-500/5">
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm font-bold text-primary">
              <Sparkles className="size-4" />
              {briefingQuery.data.headline}
            </CardTitle>
            <CardDescription className="text-xs text-foreground/90">
              {briefingQuery.data.summary.replace(/\*\*/g, '')}
            </CardDescription>
          </CardHeader>
          <CardContent className="pt-0">
            <ul className="space-y-1 text-xs text-muted-foreground">
              {briefingQuery.data.priority_bullets.map((b, i) => (
                <li key={i} className="flex items-start gap-1.5">
                  <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-primary" />
                  <span>{b.replace(/\*\*/g, '')}</span>
                </li>
              ))}
            </ul>
          </CardContent>
        </Card>
      )}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card className="relative pt-0">
          <div className="h-1 w-full bg-gradient-to-r from-destructive to-warning" />
          <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
            <CardDescription className="text-xs font-semibold uppercase">
              Cảnh báo tồn kho mở
            </CardDescription>
            <div className="flex size-8 items-center justify-center rounded-lg bg-destructive/10 text-destructive">
              <AlertTriangle className="size-4" />
            </div>
          </CardHeader>
          <CardContent>
            <p className="font-heading text-2xl font-bold tabular-nums">
              {formatNumber(data.openAlertsTotal)}
            </p>
            <p className="mt-1 text-xs text-muted-foreground tabular-nums">
              {formatNumber(data.criticalAlertsCount)} cảnh báo CRITICAL / HIGH
            </p>
          </CardContent>
        </Card>

        <Card className="relative pt-0">
          <div className="h-1 w-full bg-gradient-to-r from-warning to-primary" />
          <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
            <CardDescription className="text-xs font-semibold uppercase">
              Nguy cơ thiếu / Hết hàng
            </CardDescription>
            <div className="flex size-8 items-center justify-center rounded-lg bg-warning/15 text-warning">
              <PackageMinus className="size-4" />
            </div>
          </CardHeader>
          <CardContent>
            <p className="font-heading text-2xl font-bold tabular-nums">
              {formatNumber(data.stockRiskCount)}
            </p>
            <p className="mt-1 text-xs text-muted-foreground tabular-nums">
              {formatNumber(data.overstockOrSlowCount)} tồn quá mức / chậm luân chuyển
            </p>
          </CardContent>
        </Card>

        <Card className="relative pt-0">
          <div className="h-1 w-full bg-gradient-to-r from-primary to-info" />
          <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
            <CardDescription className="text-xs font-semibold uppercase">
              Đề xuất nhập gần nhất
            </CardDescription>
            <div className="flex size-8 items-center justify-center rounded-lg bg-primary/10 text-primary">
              <PackagePlus className="size-4" />
            </div>
          </CardHeader>
          <CardContent>
            <p className="font-heading text-2xl font-bold tabular-nums">
              {formatNumber(data.latestReorderCount)}
            </p>
            {canViewReorder && (
              <button
                type="button"
                onClick={() => onNavigateTab('reorder')}
                className="mt-1 inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline"
              >
                Mở tab Gợi ý nhập hàng
                <ArrowRight className="size-3" />
              </button>
            )}
          </CardContent>
        </Card>

        <Card className="relative pt-0">
          <div className="h-1 w-full bg-gradient-to-r from-success to-chart-1" />
          <CardHeader className="flex flex-row items-center justify-between pt-3 pb-1">
            <CardDescription className="text-xs font-semibold uppercase">
              Phân tích dự báo đã chạy
            </CardDescription>
            <div className="flex size-8 items-center justify-center rounded-lg bg-success/10 text-success">
              <TrendingUp className="size-4" />
            </div>
          </CardHeader>
          <CardContent>
            <p className="font-heading text-2xl font-bold tabular-nums">
              {formatNumber(data.totalForecastRuns)}
            </p>
            <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground">
              <Clock className="size-3" />
              {data.lastAnalysisAt ? formatDateTime(data.lastAnalysisAt) : 'Chưa chạy phân tích'}
            </p>
          </CardContent>
        </Card>
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base font-bold">
              <Activity className="size-4 text-primary" />
              Phân bố cảnh báo đang mở
            </CardTitle>
            <CardDescription>Tổng hợp theo loại bất thường</CardDescription>
          </CardHeader>
          <CardContent>
            {breakdownEntries.length === 0 ? (
              <p className="py-6 text-center text-xs text-muted-foreground">
                Không có cảnh báo đang mở. Nhấn quét bất thường ở tab Cảnh báo để cập nhật.
              </p>
            ) : (
              <div className="space-y-2.5">
                {breakdownEntries.map(([type, count]) => (
                  <div
                    key={type}
                    className="flex items-center justify-between rounded-xl border border-border/70 bg-muted/25 px-3 py-2 text-xs"
                  >
                    <StatusBadge status={type} />
                    <span className="font-heading text-sm font-bold tabular-nums">
                      {formatNumber(count)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>

        <Card className="lg:col-span-2">
          <CardHeader className="flex flex-row items-center justify-between">
            <div>
              <CardTitle className="text-base font-bold">Cảnh báo ưu tiên gần nhất</CardTitle>
              <CardDescription>Dữ liệu lưu thực tế từ lần quét bất thường gần nhất</CardDescription>
            </div>
            <div className="flex gap-2">
              {canViewForecast && (
                <Button variant="outline" size="xs" onClick={() => onNavigateTab('forecast')}>
                  Dự báo nhu cầu
                </Button>
              )}
              {canViewAlerts && (
                <Button size="xs" onClick={() => onNavigateTab('anomalies')}>
                  Xem tất cả cảnh báo
                </Button>
              )}
            </div>
          </CardHeader>
          <CardContent>
            {data.recentAlerts.length === 0 ? (
              <EmptyState
                title="Chưa có cảnh báo tồn kho mở"
                description="Hệ thống chưa phát hiện bất thường nào đang chờ xử lý."
                className="py-8"
              />
            ) : (
              <div className="space-y-2">
                {data.recentAlerts.map((alert) => (
                  <div
                    key={alert.id}
                    className="flex flex-col justify-between gap-2 rounded-xl border border-border/70 bg-muted/20 p-3 sm:flex-row sm:items-center"
                  >
                    <div className="min-w-0 space-y-0.5">
                      <div className="flex flex-wrap items-center gap-2">
                        <StatusBadge status={alert.severity} />
                        <span className="font-mono text-xs font-semibold">{alert.sku}</span>
                        <span className="text-xs font-medium text-foreground">
                          {alert.productName}
                        </span>
                        <span className="text-xs text-muted-foreground">· {alert.warehouseName}</span>
                      </div>
                      <p className="text-xs text-muted-foreground">{alert.description}</p>
                    </div>
                    <span className="shrink-0 font-mono text-[11px] text-muted-foreground">
                      {formatDateTime(alert.detectedAt)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  )
}
