import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, Check, CheckCheck, EyeOff, Search } from 'lucide-react'
import { toast } from 'sonner'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatDateTime, formatNumber } from '@/design-system/tokens'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import {
  listInventoryAlertsApi,
  runAnomalyScanApi,
  updateAlertStatusApi,
  type AiInventoryAlertItem,
} from '../api/ai.api'

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function AlertsPanel({ warehouses }: { warehouses: readonly WarehouseItem[] }) {
  const queryClient = useQueryClient()
  const [warehouseId, setWarehouseId] = useState('')
  const [statusFilter, setStatusFilter] = useState('OPEN')
  const [severityFilter, setSeverityFilter] = useState('')
  const [typeFilter, setTypeFilter] = useState('')
  const [lookbackDays, setLookbackDays] = useState('30')
  const [slowMovingDays, setSlowMovingDays] = useState('30')
  const [page, setPage] = useState(0)

  const alertsQuery = useQuery({
    queryKey: ['ai', 'alerts', { statusFilter, severityFilter, typeFilter, warehouseId, page }],
    queryFn: () =>
      listInventoryAlertsApi({
        status: statusFilter || undefined,
        severity: severityFilter || undefined,
        alertType: typeFilter || undefined,
        warehouseId: warehouseId ? Number(warehouseId) : undefined,
        page,
        size: 15,
      }),
  })

  const scanMutation = useMutation({
    mutationFn: runAnomalyScanApi,
    onSuccess: (res) => {
      toast.success(`Đã quét xong: phát hiện ${res.anomalies.length} bất thường`)
      void queryClient.invalidateQueries({ queryKey: ['ai', 'alerts'] })
      void queryClient.invalidateQueries({ queryKey: ['ai', 'overview'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const statusMutation = useMutation({
    mutationFn: ({
      id,
      status,
    }: {
      id: number
      status: 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED' | 'DISMISSED'
    }) => updateAlertStatusApi(id, status),
    onSuccess: () => {
      toast.success('Đã cập nhật trạng thái cảnh báo')
      void queryClient.invalidateQueries({ queryKey: ['ai', 'alerts'] })
      void queryClient.invalidateQueries({ queryKey: ['ai', 'overview'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const handleScan = () => {
    const lb = Number(lookbackDays)
    const sm = Number(slowMovingDays)
    if (!Number.isFinite(lb) || lb < 7 || lb > 365 || !Number.isFinite(sm) || sm < 7 || sm > 365) {
      toast.error('Lookback và ngưỡng tồn lâu phải từ 7 đến 365 ngày.')
      return
    }
    scanMutation.mutate({
      warehouseId: warehouseId ? Number(warehouseId) : undefined,
      lookbackDays: lb,
      slowMovingDays: sm,
    })
  }

  const columns: DataTableColumn<AiInventoryAlertItem>[] = [
    {
      key: 'type',
      header: 'Loại & Mức độ',
      render: (r) => (
        <div className="space-y-1">
          <div className="flex flex-wrap items-center gap-1.5">
            <StatusBadge status={r.severity} />
            <span className="font-mono text-xs font-semibold text-foreground">{r.alertType}</span>
          </div>
          <StatusBadge status={r.status} />
        </div>
      ),
    },
    {
      key: 'product',
      header: 'Sản phẩm & Kho',
      render: (r) => (
        <div>
          <p className="font-medium">{r.productName}</p>
          <p className="font-mono text-xs text-muted-foreground">
            {r.sku} · {r.warehouseName}
          </p>
        </div>
      ),
    },
    {
      key: 'values',
      header: 'Thực tế / Ngưỡng',
      className: 'text-right tabular-nums text-xs',
      render: (r) => (
        <div>
          <p className="font-semibold">{formatNumber(r.actualValue)}</p>
          <p className="text-muted-foreground">
            Chuẩn: {r.expectedValue != null ? formatNumber(r.expectedValue) : '—'}
          </p>
        </div>
      ),
    },
    {
      key: 'description',
      header: 'Chi tiết & Khuyến nghị xử lý',
      render: (r) => (
        <div className="max-w-sm space-y-1 text-xs">
          <p className="text-foreground">{r.description}</p>
          {r.recommendation && (
            <p className="text-muted-foreground">Đề xuất: {r.recommendation}</p>
          )}
          <p className="text-[11px] text-muted-foreground/80">
            Phát hiện: {formatDateTime(r.detectedAt)}
            {r.handledBy ? ` · Xử lý: ${r.handledBy}` : ''}
          </p>
        </div>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (r) => (
        <PermissionGate permission={PERMISSIONS.AI_ALERT_MANAGE}>
          <div className="flex items-center justify-end gap-1">
            {r.status === 'OPEN' && (
              <Button
                variant="outline"
                size="xs"
                title="Đánh dấu đã xem"
                disabled={statusMutation.isPending}
                onClick={() => statusMutation.mutate({ id: r.id, status: 'ACKNOWLEDGED' })}
              >
                <Check className="size-3.5" />
                Đã xem
              </Button>
            )}
            {(r.status === 'OPEN' || r.status === 'ACKNOWLEDGED') && (
              <>
                <Button
                  variant="outline"
                  size="xs"
                  title="Đánh dấu đã xử lý"
                  disabled={statusMutation.isPending}
                  onClick={() => statusMutation.mutate({ id: r.id, status: 'RESOLVED' })}
                >
                  <CheckCheck className="size-3.5 text-success" />
                </Button>
                <Button
                  variant="ghost"
                  size="xs"
                  title="Bỏ qua cảnh báo"
                  disabled={statusMutation.isPending}
                  onClick={() => statusMutation.mutate({ id: r.id, status: 'DISMISSED' })}
                >
                  <EyeOff className="size-3.5 text-muted-foreground" />
                </Button>
              </>
            )}
          </div>
        </PermissionGate>
      ),
    },
  ]

  return (
    <div className="space-y-4">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base font-bold">
            <AlertTriangle className="size-4 text-warning" />
            Phát hiện & Quản lý cảnh báo tồn kho bất thường
          </CardTitle>
          <CardDescription>
            Kết hợp Rule-based (Hết hàng, Tồn thấp, Tồn quá mức, Chậm luân chuyển) và thống kê ML (Z-score biến động nhu cầu, IsolationForest giao dịch đột biến).
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3 sm:flex-row sm:items-end">
          <div className="space-y-1 sm:w-56">
            <label className="text-xs font-medium text-muted-foreground">Kho quét</label>
            <select
              value={warehouseId}
              onChange={(e) => {
                setWarehouseId(e.target.value)
                setPage(0)
              }}
              className={`${selectClass} w-full`}
            >
              <option value="">Toàn phạm vi được cấp</option>
              {warehouses.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>
          </div>
          <div className="space-y-1 sm:w-32">
            <label className="text-xs font-medium text-muted-foreground">Lookback (ngày)</label>
            <Input
              type="number"
              min={7}
              max={365}
              value={lookbackDays}
              onChange={(e) => setLookbackDays(e.target.value)}
            />
          </div>
          <div className="space-y-1 sm:w-36">
            <label className="text-xs font-medium text-muted-foreground">Ngưỡng tồn lâu</label>
            <Input
              type="number"
              min={7}
              max={365}
              value={slowMovingDays}
              onChange={(e) => setSlowMovingDays(e.target.value)}
            />
          </div>
          <Button onClick={handleScan} disabled={scanMutation.isPending}>
            <Search className="size-4" />
            {scanMutation.isPending ? 'Đang quét...' : 'Quét bất thường ngay'}
          </Button>
        </CardContent>
      </Card>

      <DataTable
        columns={columns}
        rows={alertsQuery.data?.items ?? []}
        getRowId={(r) => r.id}
        isLoading={alertsQuery.isLoading}
        errorMessage={alertsQuery.error ? normalizeApiError(alertsQuery.error).message : null}
        onRetry={() => alertsQuery.refetch()}
        filterSlot={
          <div className="flex flex-wrap gap-2">
            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value)
                setPage(0)
              }}
              className={selectClass}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="OPEN">OPEN</option>
              <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
              <option value="RESOLVED">RESOLVED</option>
              <option value="DISMISSED">DISMISSED</option>
            </select>
            <select
              value={severityFilter}
              onChange={(e) => {
                setSeverityFilter(e.target.value)
                setPage(0)
              }}
              className={selectClass}
            >
              <option value="">Mọi mức độ</option>
              <option value="CRITICAL">CRITICAL</option>
              <option value="HIGH">HIGH</option>
              <option value="MEDIUM">MEDIUM</option>
              <option value="LOW">LOW</option>
            </select>
            <select
              value={typeFilter}
              onChange={(e) => {
                setTypeFilter(e.target.value)
                setPage(0)
              }}
              className={selectClass}
            >
              <option value="">Mọi loại cảnh báo</option>
              <option value="OUT_OF_STOCK">OUT_OF_STOCK</option>
              <option value="LOW_STOCK">LOW_STOCK</option>
              <option value="OVERSTOCK">OVERSTOCK</option>
              <option value="SLOW_MOVING">SLOW_MOVING</option>
              <option value="ABNORMAL_MOVEMENT">ABNORMAL_MOVEMENT</option>
              <option value="DEMAND_ANOMALY">DEMAND_ANOMALY</option>
            </select>
          </div>
        }
        page={alertsQuery.data?.page ?? page}
        size={alertsQuery.data?.size ?? 15}
        totalElements={alertsQuery.data?.totalElements ?? 0}
        totalPages={alertsQuery.data?.totalPages ?? 1}
        onPageChange={setPage}
      />
    </div>
  )
}
