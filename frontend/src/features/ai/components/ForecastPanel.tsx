import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Sparkles, TrendingUp } from 'lucide-react'
import { useForm } from 'react-hook-form'
import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { toast } from 'sonner'
import { z } from 'zod'
import { ErrorState } from '@/components/common/ErrorState'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { formatNumber } from '@/design-system/tokens'
import type { ProductItem } from '@/features/masterdata/api/masterdata.api'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { runForecastApi } from '../api/ai.api'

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
  const chartData = (result?.daily_forecast ?? []).map((item) => ({
    label: `Ngày ${item.day_index}`,
    quantity: Number(item.predicted_quantity.toFixed(2)),
  }))

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <TrendingUp className="size-4 text-primary" />
            Dự báo nhu cầu xuất kho
          </CardTitle>
          <CardDescription>
            Phân tích lịch sử xuất kho thực tế qua Python FastAPI AI Service cho khung 7, 14 hoặc 30 ngày tới.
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
                <option value="">Toàn hệ thống</option>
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
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Tổng nhu cầu dự báo ({result.horizon_days} ngày)</p>
                <p className="mt-1 font-heading text-xl font-bold tabular-nums">
                  {formatNumber(Math.round(result.predicted_total_demand * 100) / 100)}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Trung bình mỗi ngày</p>
                <p className="mt-1 font-heading text-xl font-bold tabular-nums">
                  {formatNumber(Math.round(result.daily_average_demand * 100) / 100)}
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Độ tin cậy mô hình</p>
                <p className="mt-1 font-heading text-xl font-bold text-primary tabular-nums">
                  {Math.round(result.confidence_score * 100)}%
                </p>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="pt-4">
                <p className="text-xs text-muted-foreground">Thuật toán & SKU</p>
                <p className="mt-1 truncate text-sm font-semibold">{result.method}</p>
                <p className="font-mono text-xs text-muted-foreground">{result.sku}</p>
              </CardContent>
            </Card>
          </div>

          <Card>
            <CardHeader>
              <CardTitle className="text-base">Biểu đồ dự báo theo ngày</CardTitle>
            </CardHeader>
            <CardContent className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={chartData} margin={{ top: 8, right: 16, left: 0, bottom: 0 }}>
                  <defs>
                    <linearGradient id="forecastFill" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="var(--color-chart-1)" stopOpacity={0.35} />
                      <stop offset="95%" stopColor="var(--color-chart-1)" stopOpacity={0.02} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" className="stroke-border" />
                  <XAxis dataKey="label" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Area
                    type="monotone"
                    dataKey="quantity"
                    name="SL dự báo"
                    stroke="var(--color-chart-1)"
                    strokeWidth={2}
                    fill="url(#forecastFill)"
                  />
                </AreaChart>
              </ResponsiveContainer>
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  )
}
