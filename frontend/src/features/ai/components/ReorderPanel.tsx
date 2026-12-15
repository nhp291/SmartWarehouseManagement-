import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { CheckCircle2, PackagePlus, Search } from 'lucide-react'
import { toast } from 'sonner'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { ErrorState } from '@/components/common/ErrorState'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatNumber } from '@/design-system/tokens'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { runReorderScanApi, type ReorderRecommendationItem } from '../api/ai.api'

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function ReorderPanel({ warehouses }: { warehouses: readonly WarehouseItem[] }) {
  const [warehouseId, setWarehouseId] = useState('')
  const [lookbackDays, setLookbackDays] = useState('30')
  const [reviewPeriodDays, setReviewPeriodDays] = useState('14')

  const mutation = useMutation({
    mutationFn: runReorderScanApi,
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const handleScan = () => {
    const lb = Number(lookbackDays)
    const rev = Number(reviewPeriodDays)
    if (!Number.isFinite(lb) || lb < 7 || lb > 365) {
      toast.error('Lookback phải từ 7 đến 365 ngày.')
      return
    }
    if (!Number.isFinite(rev) || rev < 1 || rev > 90) {
      toast.error('Chu kỳ bổ sung phải từ 1 đến 90 ngày.')
      return
    }
    mutation.mutate({
      warehouseId: warehouseId ? Number(warehouseId) : undefined,
      lookbackDays: lb,
      reviewPeriodDays: rev,
    })
  }

  const columns: DataTableColumn<ReorderRecommendationItem>[] = [
    {
      key: 'product',
      header: 'Sản phẩm & Kho',
      render: (r) => (
        <div>
          <p className="font-medium text-foreground">{r.product_name}</p>
          <p className="font-mono text-xs text-muted-foreground">
            {r.sku} · {r.warehouse_name ?? `Kho #${r.warehouse_id}`}
          </p>
        </div>
      ),
    },
    {
      key: 'stock',
      header: 'Khả dụng / Đang chờ nhập',
      className: 'text-right tabular-nums text-xs',
      render: (r) => (
        <div>
          <p className="font-semibold text-foreground">
            {formatNumber(r.available_quantity)} {r.unit_code ?? ''}
          </p>
          <p className="text-muted-foreground">Chờ nhập PO: +{formatNumber(r.incoming_quantity)}</p>
        </div>
      ),
    },
    {
      key: 'rop',
      header: 'Safety / ROP / Dự báo',
      className: 'text-right tabular-nums text-xs',
      render: (r) => (
        <div>
          <p>
            {formatNumber(r.safety_stock)} / <strong>{formatNumber(r.reorder_point)}</strong>
          </p>
          <p className="text-muted-foreground">Nhu cầu kỳ: {formatNumber(r.forecast_demand)}</p>
        </div>
      ),
    },
    {
      key: 'recommended',
      header: 'SL đề xuất nhập',
      className: 'text-right tabular-nums',
      render: (r) => (
        <span className="font-heading text-sm font-bold text-primary">
          {formatNumber(r.recommended_order_quantity)} {r.unit_code ?? ''}
        </span>
      ),
    },
    {
      key: 'urgency',
      header: 'Ưu tiên',
      render: (r) => <StatusBadge status={r.urgency} />,
    },
    {
      key: 'rationale',
      header: 'NCC gợi ý & Giải thích',
      render: (r) => (
        <div className="max-w-xs text-xs">
          <p className="font-semibold text-foreground">
            {r.suggested_supplier_name ?? 'Chưa có NCC'} ({r.lead_time_days} ngày)
          </p>
          <p className="text-muted-foreground">{r.rationale}</p>
        </div>
      ),
    },
  ]

  const skippedCount = mutation.data?.skipped_covered_by_incoming ?? 0

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base font-bold">
            <PackagePlus className="size-4 text-primary" />
            Gợi ý tái đặt hàng thông minh (Smart Reorder)
          </CardTitle>
          <CardDescription>
            Tính toán theo Vị thế tồn kho ròng (Khả dụng + PO đang chờ nhập) so với Điểm đặt hàng lại (ROP = Nhu cầu Lead Time + Safety Stock) để tránh đặt trùng.
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3 sm:flex-row sm:items-end">
          <div className="space-y-1 sm:w-60">
            <label className="text-xs font-medium text-muted-foreground">Kho</label>
            <select
              value={warehouseId}
              onChange={(e) => setWarehouseId(e.target.value)}
              className={`${selectClass} w-full`}
            >
              <option value="">Toàn hệ thống</option>
              {warehouses.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>
          </div>
          <div className="space-y-1 sm:w-36">
            <label className="text-xs font-medium text-muted-foreground">Lookback (ngày)</label>
            <Input
              type="number"
              min={7}
              max={365}
              value={lookbackDays}
              onChange={(e) => setLookbackDays(e.target.value)}
            />
          </div>
          <div className="space-y-1 sm:w-40">
            <label className="text-xs font-medium text-muted-foreground">Chu kỳ phủ (ngày)</label>
            <Input
              type="number"
              min={1}
              max={90}
              value={reviewPeriodDays}
              onChange={(e) => setReviewPeriodDays(e.target.value)}
            />
          </div>
          <Button onClick={handleScan} disabled={mutation.isPending}>
            <Search className="size-4" />
            {mutation.isPending ? 'Đang quét...' : 'Phân tích đề xuất'}
          </Button>
        </CardContent>
      </Card>

      {skippedCount > 0 && (
        <div className="flex items-center gap-2 rounded-xl border border-success/30 bg-success/10 px-4 py-2.5 text-xs text-foreground">
          <CheckCircle2 className="size-4 shrink-0 text-success" />
          <span>
            Đã tự động loại trừ <strong>{skippedCount}</strong> mặt hàng tồn thấp nhưng đã có đơn mua hàng (PO) đang chờ nhập đủ bù đắp, tránh đặt trùng.
          </span>
        </div>
      )}

      {mutation.error ? (
        <ErrorState
          message={normalizeApiError(mutation.error).message}
          code={normalizeApiError(mutation.error).code}
          onRetry={handleScan}
        />
      ) : (
        <DataTable
          columns={columns}
          rows={mutation.data?.recommendations ?? []}
          getRowId={(r) => `${r.warehouse_id}-${r.product_id}`}
          isLoading={mutation.isPending}
          emptyTitle={
            mutation.data ? 'Không có sản phẩm cần đặt thêm hàng' : 'Chưa chạy phân tích'
          }
          emptyDescription={
            mutation.data
              ? 'Tất cả sản phẩm hiện đều đủ tồn khả dụng + hàng chờ nhập.'
              : 'Nhấn "Phân tích đề xuất" để hệ thống đánh giá tồn kho thực tế.'
          }
        />
      )}
    </div>
  )
}
