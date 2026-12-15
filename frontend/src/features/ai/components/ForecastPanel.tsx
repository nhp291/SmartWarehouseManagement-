import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { AlertCircle, Clock, Sparkles, TrendingUp } from 'lucide-react'
import { useForm } from 'react-hook-form'
import {
  Area,
  ComposedChart,
  CartesianGrid,
  Line,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { toast } from 'sonner'
import { z } from 'zod'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { ErrorState } from '@/components/common/ErrorState'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { formatDate, formatDateTime, formatNumber } from '@/design-system/tokens'
import type { ProductItem } from '@/features/masterdata/api/masterdata.api'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { runForecastApi, type ForecastDayItem } from '../api/ai.api'

const forecastSchema = z.object({
  productId: z.coerce.number().int().positive('Vui lòng chọn sản phẩm'),
  warehouseId: z.string().optional(),
  horizonDays: z.enum(['7', '14', '30']),
})

const selectClass =
  'h-9 w-full rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

interface ForecastPanelProps {
  products: readonly ProductItem[]
  warehouses: readonly WarehouseItem[]
}

export function ForecastPanel({ products, warehouses }: ForecastPanelProps) {
  const form = useForm({
    resolver: zodResolver(forecastSchema),
    defaultValues: {
      productId: 0,
      warehouseId: '',
      horizonDays: '14' as const,
    },
  })

  const mutation = useMutation({
    mutationFn: runForecastApi,
    onError: (err) => {
      toast.error(normalizeApiError(err).message)
    },
  })

  const handleSubmit = form.handleSubmit((values) => {
    mutation.mutate({
      productId: values.productId,
      warehouseId: values.warehouseId ? Number(values.warehouseId) : undefined,
      horizonDays: Number(values.horizonDays) as 7 | 14 | 30,
    })
  })

  const result = mutation.data

  const chartData = result
    ? [
        ...(result.history_series ?? []).map((pt) => ({
          label: formatDate(pt.date),
          actual: Number(pt.outbound_quantity.toFixed(2)),
          forecast: null as number | null,
          upperBound: null as number | null,
        })),
        ...result.daily_forecast.map((item) => ({
          label: item.forecast_date ? formatDate(item.forecast_date) : `Ngày ${item.day_index}`,
          actual: null as number | null,
          forecast: Number(item.predicted_quantity.toFixed(2)),
          upperBound: item.upper_bound != null ? Number(item.upper_bound.toFixed(2)) : null,
        })),
      ]
    : []

  const columns: DataTableColumn<ForecastDayItem>[] = [
    {
      key: 'day',
      header: 'Ngày',
      render: (r) => (
        <span className="font-mono text-xs font-medium">
          #{r.day_index} · {r.forecast_date ? formatDate(r.forecast_date) : '—'}
        </span>
      ),
    },
    {
      key: 'qty',
      header: 'Nhu cầu dự báo',
      className: 'text-right tabular-nums font-semibold text-primary',
      render: (r) => <span>{formatNumber(r.predicted_quantity)}</span>,
    },
    {
      key: 'range',
      header: 'Khoảng dao động (80%)',
      className: 'text-right tabular-nums text-xs text-muted-foreground',
      render: (r) => (
        <span>
          {r.lower_bound != null && r.upper_bound != null
            ? `${formatNumber(r.lower_bound)} – ${formatNumber(r.upper_bound)}`
            : '—'}
        </span>
      ),
    },
  ]

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base font-bold">
            <TrendingUp className="size-4 text-primary" />
            Dự báo nhu cầu xuất kho (7 / 14 / 30 ngày)
          </CardTitle>
          <CardDescription>
            So sánh mô hình Moving Average Baseline, Weighted MA, Exponential Smoothing và Ridge Regression theo kiểm thử thời gian thực.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="grid gap-3 sm:grid-cols-4 sm:items-end">
            <div className="space-y-1 sm:col-span-2">
              <label className="text-xs font-medium text-muted-foreground">Sản phẩm *</label>
              <select {...form.register('productId')} className={selectClass}>
                <option value={0}>-- Chọn sản phẩm --</option>
                {products.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.sku} — {p.name}
                  </option>
                ))}
              </select>
              {form.formState.errors.productId && (
                <p className="text-xs text-destructive">
                  {form.formState.errors.productId.message}
                </p>
              )}
            </div>

            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Kho (tùy chọn)</label>
              <select {...form.register('warehouseId')} className={selectClass}>
                <option value="">Tất cả kho được phép</option>
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex gap-2">
              <div className="flex-1 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">Kỳ dự báo</label>
                <select {...form.register('horizonDays')} className={selectClass}>
                  <option value="7">7 ngày</option>
                  <option value="14">14 ngày</option>
                  <option value="30">30 ngày</option>
                </select>
              </div>
              <Button type="submit" disabled={mutation.isPending} className="self-end">
                <Sparkles className="size-4" />
                {mutation.isPending ? 'Đang tính...' : 'Chạy dự báo'}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>

      {mutation.error && (
        <ErrorState
          message={normalizeApiError(mutation.error).message}
          code={normalizeApiError(mutation.error).code}
          onRetry={() => handleSubmit()}
        />
      )}

      {result && (
        <div className="space-y-4">
          {result.warning && (
            <div className="flex items-start gap-2 rounded-xl border border-warning/40 bg-warning/10 px-4 py-3 text-xs text-foreground">
              <AlertCircle className="mt-0.5 size-4 shrink-0 text-warning" />
              <p>{result.warning}</p>
            </div>
          )}

          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">
                  Tổng nhu cầu dự báo ({result.horizon_days} ngày)
                </p>
                <p className="mt-1 font-heading text-2xl font-bold tabular-nums">
                  {formatNumber(result.predicted_total_demand)}
                </p>
                <p className="mt-1 text-[11px] text-muted-foreground">
                  {result.product_name ?? result.sku}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Trung bình mỗi ngày</p>
                <p className="mt-1 font-heading text-2xl font-bold tabular-nums">
                  {formatNumber(result.daily_average_demand)}
                </p>
                <Badge variant="outline" className="mt-1 text-[10px]">
                  Chất lượng dữ liệu: {result.data_quality}
                </Badge>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Độ tin cậy & Thuật toán</p>
                <p className="mt-1 font-heading text-2xl font-bold text-primary tabular-nums">
                  {Math.round(result.confidence_score * 100)}%
                </p>
                <p className="mt-1 truncate font-mono text-[11px] text-muted-foreground">
                  {result.method}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Chỉ số sai số Holdout (MAE / RMSE)</p>
                {result.evaluation_metrics ? (
                  <>
                    <p className="mt-1 font-heading text-lg font-bold tabular-nums">
                      {result.evaluation_metrics.mae ?? '—'} / {result.evaluation_metrics.rmse ?? '—'}
                    </p>
                    <p className="mt-1 text-[11px] text-muted-foreground">
                      WAPE: {result.evaluation_metrics.wape != null ? `${(result.evaluation_metrics.wape * 100).toFixed(1)}%` : '—'} · Holdout {result.evaluation_metrics.holdout_days}d
                    </p>
                  </>
                ) : (
                  <p className="mt-1 text-xs text-muted-foreground">
                    Chưa đủ dữ liệu (&lt; 7 ngày) để đo holdout trung thực.
                  </p>
                )}
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <CardTitle className="text-base font-bold">
                  Lịch sử xuất kho & Đường dự báo
                </CardTitle>
                <CardDescription className="flex items-center gap-1.5">
                  <Clock className="size-3.5" />
                  Cập nhật lúc {formatDateTime(result.generated_at)}
                </CardDescription>
              </div>
              <div className="flex flex-wrap items-center gap-2 text-xs">
                <span className="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5">
                  <span className="size-2 rounded-full bg-chart-2" />
                  Lịch sử thực tế
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5">
                  <span className="size-2 rounded-full bg-chart-1" />
                  Dự báo AI
                </span>
              </div>
            </CardHeader>
            <CardContent className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <ComposedChart data={chartData} margin={{ top: 8, right: 16, left: 0, bottom: 0 }}>
                  <defs>
                    <linearGradient id="forecastBand" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="var(--chart-1)" stopOpacity={0.32} />
                      <stop offset="95%" stopColor="var(--chart-1)" stopOpacity={0.02} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} className="stroke-border/70" />
                  <XAxis dataKey="label" tick={{ fontSize: 11 }} axisLine={false} tickLine={false} />
                  <YAxis tick={{ fontSize: 11 }} axisLine={false} tickLine={false} />
                  <Tooltip />
                  <Area
                    type="monotone"
                    dataKey="actual"
                    name="Thực tế lịch sử"
                    stroke="var(--chart-2)"
                    fill="var(--chart-2)"
                    fillOpacity={0.14}
                    strokeWidth={2}
                    connectNulls={false}
                  />
                  <Area
                    type="monotone"
                    dataKey="forecast"
                    name="Dự báo nhu cầu"
                    stroke="var(--chart-1)"
                    fill="url(#forecastBand)"
                    strokeWidth={2.3}
                    connectNulls={false}
                  />
                  <Line
                    type="monotone"
                    dataKey="upperBound"
                    name="Biên trên (80%)"
                    stroke="var(--chart-3)"
                    strokeDasharray="4 4"
                    dot={false}
                    connectNulls={false}
                  />
                </ComposedChart>
              </ResponsiveContainer>
            </CardContent>
          </Card>

          <DataTable
            columns={columns}
            rows={result.daily_forecast}
            getRowId={(r) => r.day_index}
          />
        </div>
      )}
    </div>
  )
}
