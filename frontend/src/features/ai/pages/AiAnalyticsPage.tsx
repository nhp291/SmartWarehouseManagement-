import { useMemo, useState } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import {
  AlertTriangle,
  History,
  Info,
  PackagePlus,
  Search,
} from 'lucide-react'
import { toast } from 'sonner'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { ErrorState } from '@/components/common/ErrorState'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { formatDateTime, formatNumber } from '@/design-system/tokens'
import { listProductsApi } from '@/features/masterdata/api/masterdata.api'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import {
  listAiHistoryApi,
  runAnomalyScanApi,
  runReorderScanApi,
  type AiHistoryItem,
  type AnomalyFinding,
  type ReorderRecommendationItem,
} from '../api/ai.api'
import { AssistantPanel } from '../components/AssistantPanel'
import { ForecastPanel } from '../components/ForecastPanel'

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function AiAnalyticsPage() {
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canForecast = hasPermission(PERMISSIONS.AI_FORECAST_READ)
  const canReorder = hasPermission(PERMISSIONS.AI_REORDER_READ)
  const canAnomaly = hasPermission(PERMISSIONS.AI_ANOMALY_READ)
  const canAssistant = hasPermission(PERMISSIONS.AI_ASSISTANT_ASK)
  const canHistory = canForecast || canReorder || canAnomaly

  const defaultTab = useMemo(() => {
    if (canForecast) return 'forecast'
    if (canReorder) return 'reorder'
    if (canAnomaly) return 'anomalies'
    if (canAssistant) return 'assistant'
    return 'history'
  }, [canAnomaly, canAssistant, canForecast, canReorder])

  const [tab, setTab] = useState(defaultTab)

  const [reorderWarehouseId, setReorderWarehouseId] = useState('')
  const [reorderLookback, setReorderLookback] = useState('30')

  const [anomalyWarehouseId, setAnomalyWarehouseId] = useState('')
  const [anomalyLookback, setAnomalyLookback] = useState('30')
  const [slowMovingDays, setSlowMovingDays] = useState('30')

  const [historyType, setHistoryType] = useState('')
  const [historyPage, setHistoryPage] = useState(0)

  const productsQuery = useQuery({
    queryKey: ['ai', 'ref-products'],
    queryFn: () => listProductsApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canForecast,
  })

  const warehousesQuery = useQuery({
    queryKey: ['ai', 'ref-warehouses'],
    queryFn: () => listWarehousesApi({ status: 'ACTIVE', page: 0, size: 100 }),
  })

  const reorderMutation = useMutation({
    mutationFn: runReorderScanApi,
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const anomalyMutation = useMutation({
    mutationFn: runAnomalyScanApi,
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const historyQuery = useQuery({
    queryKey: ['ai', 'history', { historyType, historyPage }],
    queryFn: () =>
      listAiHistoryApi({
        type: historyType || undefined,
        page: historyPage,
        size: 15,
      }),
    enabled: canHistory && tab === 'history',
  })

  const handleReorderScan = () => {
    const days = Number(reorderLookback)
    if (!Number.isFinite(days) || days < 7 || days > 365) {
      toast.error('Số ngày phân tích phải từ 7 đến 365.')
      return
    }
    reorderMutation.mutate({
      warehouseId: reorderWarehouseId ? Number(reorderWarehouseId) : undefined,
      lookbackDays: days,
    })
  }

  const handleAnomalyScan = () => {
    const days = Number(anomalyLookback)
    const slowDays = Number(slowMovingDays)
    if (!Number.isFinite(days) || days < 7 || days > 365) {
      toast.error('Lookback phải từ 7 đến 365 ngày.')
      return
    }
    if (!Number.isFinite(slowDays) || slowDays < 7 || slowDays > 365) {
      toast.error('Ngưỡng tồn lâu phải từ 7 đến 365 ngày.')
      return
    }
    anomalyMutation.mutate({
      warehouseId: anomalyWarehouseId ? Number(anomalyWarehouseId) : undefined,
      lookbackDays: days,
      slowMovingDays: slowDays,
    })
  }

  const reorderColumns: DataTableColumn<ReorderRecommendationItem>[] = [
    {
      key: 'product',
      header: 'Sản phẩm',
      render: (r) => (
        <div>
          <p className="font-medium">{r.product_name}</p>
          <p className="font-mono text-xs text-muted-foreground">{r.sku}</p>
        </div>
      ),
    },
    {
      key: 'available',
      header: 'Khả dụng / Điểm đặt',
      className: 'text-right tabular-nums',
      render: (r) => (
        <span>
          {formatNumber(r.available_quantity)} / {formatNumber(r.reorder_point)}
        </span>
      ),
    },
    {
      key: 'daysOfSupply',
      header: 'Ngày còn lại',
      className: 'text-right tabular-nums',
      render: (r) => (
        <span>{r.days_of_supply != null ? `${r.days_of_supply.toFixed(1)} ngày` : '—'}</span>
      ),
    },
    {
      key: 'recommended',
      header: 'Đề xuất nhập',
      className: 'text-right tabular-nums font-semibold text-primary',
      render: (r) => <span>{formatNumber(r.recommended_order_quantity)}</span>,
    },
    {
      key: 'urgency',
      header: 'Mức độ',
      render: (r) => <StatusBadge status={r.urgency} />,
    },
    {
      key: 'supplier',
      header: 'NCC gợi ý & Lý do',
      render: (r) => (
        <div className="max-w-xs text-xs">
          <p className="font-medium">{r.suggested_supplier_name ?? 'Chưa xác định NCC'}</p>
          <p className="text-muted-foreground">{r.rationale}</p>
        </div>
      ),
    },
  ]

  const anomalyColumns: DataTableColumn<AnomalyFinding>[] = [
    {
      key: 'type',
      header: 'Loại bất thường',
      render: (r) => <span className="font-medium">{r.anomaly_type}</span>,
    },
    {
      key: 'severity',
      header: 'Mức độ',
      render: (r) => <StatusBadge status={r.severity} />,
    },
    {
      key: 'sku',
      header: 'SKU',
      render: (r) => <span className="font-mono text-xs">{r.sku}</span>,
    },
    {
      key: 'metric',
      header: 'Giá trị đo',
      className: 'text-right tabular-nums',
      render: (r) => <span>{formatNumber(r.metric_value)}</span>,
    },
    {
      key: 'description',
      header: 'Mô tả',
      render: (r) => <span className="text-sm text-muted-foreground">{r.description}</span>,
    },
  ]

  const historyColumns: DataTableColumn<AiHistoryItem>[] = [
    {
      key: 'type',
      header: 'Loại phân tích',
      render: (r) => <StatusBadge status={r.recommendationType} />,
    },
    {
      key: 'target',
      header: 'Sản phẩm / Kho',
      render: (r) => (
        <span className="text-xs text-muted-foreground">
          SP #{r.productId ?? '—'} · Kho #{r.warehouseId ?? 'Toàn bộ'}
          {r.horizonDays ? ` · ${r.horizonDays}d` : ''}
        </span>
      ),
    },
    {
      key: 'metrics',
      header: 'Chỉ số chính',
      className: 'tabular-nums text-xs',
      render: (r) => (
        <div>
          {r.predictedDemand != null && <p>Dự báo: {formatNumber(r.predictedDemand)}</p>}
          {r.recommendedQty != null && <p>Đề xuất: {formatNumber(r.recommendedQty)}</p>}
          {r.confidenceScore != null && (
            <p className="text-muted-foreground">
              Tin cậy: {Math.round(r.confidenceScore * 100)}%
            </p>
          )}
        </div>
      ),
    },
    {
      key: 'actor',
      header: 'Người yêu cầu',
      render: (r) => (
        <div className="text-xs">
          <p className="font-medium">{r.requestedBy}</p>
          <p className="text-muted-foreground">{formatDateTime(r.createdAt)}</p>
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-6">
      <PageHeader
        title="AI Analytics & Assistant"
        description="Dự báo nhu cầu, gợi ý tái đặt hàng, phát hiện bất thường và trợ lý hỏi đáp theo phân quyền RBAC."
      />

      <div className="flex items-start gap-2.5 rounded-lg border border-info/30 bg-info/10 px-4 py-3 text-xs text-foreground">
        <Info className="mt-0.5 size-4 shrink-0 text-info" />
        <p>
          AI chỉ cung cấp khuyến nghị phân tích và dự báo từ dữ liệu thực tế; mọi thao tác tạo đơn mua, phê duyệt hay điều chỉnh tồn kho đều do người dùng thực hiện theo quy trình maker-checker.
        </p>
      </div>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex-wrap">
          {canForecast && <TabsTrigger value="forecast">Dự báo nhu cầu</TabsTrigger>}
          {canReorder && <TabsTrigger value="reorder">Gợi ý nhập hàng</TabsTrigger>}
          {canAnomaly && <TabsTrigger value="anomalies">Phát hiện bất thường</TabsTrigger>}
          {canAssistant && <TabsTrigger value="assistant">Trợ lý AI</TabsTrigger>}
          {canHistory && (
            <TabsTrigger value="history" className="gap-1.5">
              <History className="size-3.5" />
              Lịch sử AI
            </TabsTrigger>
          )}
        </TabsList>

        {canForecast && (
          <TabsContent value="forecast" className="space-y-4">
            <ForecastPanel
              products={productsQuery.data?.items ?? []}
              warehouses={warehousesQuery.data?.items ?? []}
            />
          </TabsContent>
        )}

        {canReorder && (
          <TabsContent value="reorder" className="space-y-4">
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2 text-base">
                  <PackagePlus className="size-4 text-primary" />
                  Quét đề xuất tái đặt hàng thông minh
                </CardTitle>
                <CardDescription>
                  Đánh giá tồn khả dụng so với điểm đặt hàng lại (ROP) và thời gian cung ứng.
                </CardDescription>
              </CardHeader>
              <CardContent className="flex flex-col gap-3 sm:flex-row sm:items-end">
                <div className="space-y-1 sm:w-64">
                  <label className="text-xs font-medium text-muted-foreground">Kho</label>
                  <select
                    value={reorderWarehouseId}
                    onChange={(e) => setReorderWarehouseId(e.target.value)}
                    className={`${selectClass} w-full`}
                  >
                    <option value="">Toàn hệ thống</option>
                    {(warehousesQuery.data?.items ?? []).map((w) => (
                      <option key={w.id} value={w.id}>
                        {w.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="space-y-1 sm:w-40">
                  <label className="text-xs font-medium text-muted-foreground">
                    Lookback (ngày)
                  </label>
                  <Input
                    type="number"
                    min={7}
                    max={365}
                    value={reorderLookback}
                    onChange={(e) => setReorderLookback(e.target.value)}
                  />
                </div>
                <Button onClick={handleReorderScan} disabled={reorderMutation.isPending}>
                  <Search className="size-4" />
                  {reorderMutation.isPending ? 'Đang quét...' : 'Phân tích đề xuất'}
                </Button>
              </CardContent>
            </Card>

            {reorderMutation.error ? (
              <ErrorState
                message={normalizeApiError(reorderMutation.error).message}
                code={normalizeApiError(reorderMutation.error).code}
                onRetry={handleReorderScan}
              />
            ) : (
              <DataTable
                columns={reorderColumns}
                rows={reorderMutation.data?.recommendations ?? []}
                getRowId={(r) => `${r.warehouse_id}-${r.product_id}`}
                isLoading={reorderMutation.isPending}
                emptyTitle={
                  reorderMutation.data
                    ? 'Không có sản phẩm cần đặt thêm hàng'
                    : 'Chưa chạy phân tích'
                }
                emptyDescription={
                  reorderMutation.data
                    ? 'Các mặt hàng hiện đáp ứng mức tồn kho an toàn.'
                    : 'Nhấn "Phân tích đề xuất" để AI Service quét tồn kho.'
                }
              />
            )}
          </TabsContent>
        )}

        {canAnomaly && (
          <TabsContent value="anomalies" className="space-y-4">
            <Card>
              <CardHeader>
                <CardTitle className="flex items-center gap-2 text-base">
                  <AlertTriangle className="size-4 text-warning" />
                  Phát hiện biến động & tồn kho bất thường
                </CardTitle>
                <CardDescription>
                  Tìm biến động số lượng đột biến và các mặt hàng chậm luân chuyển.
                </CardDescription>
              </CardHeader>
              <CardContent className="flex flex-col gap-3 sm:flex-row sm:items-end">
                <div className="space-y-1 sm:w-64">
                  <label className="text-xs font-medium text-muted-foreground">Kho</label>
                  <select
                    value={anomalyWarehouseId}
                    onChange={(e) => setAnomalyWarehouseId(e.target.value)}
                    className={`${selectClass} w-full`}
                  >
                    <option value="">Toàn hệ thống</option>
                    {(warehousesQuery.data?.items ?? []).map((w) => (
                      <option key={w.id} value={w.id}>
                        {w.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="space-y-1 sm:w-36">
                  <label className="text-xs font-medium text-muted-foreground">
                    Lookback (ngày)
                  </label>
                  <Input
                    type="number"
                    min={7}
                    max={365}
                    value={anomalyLookback}
                    onChange={(e) => setAnomalyLookback(e.target.value)}
                  />
                </div>
                <div className="space-y-1 sm:w-40">
                  <label className="text-xs font-medium text-muted-foreground">
                    Ngưỡng tồn lâu (ngày)
                  </label>
                  <Input
                    type="number"
                    min={7}
                    max={365}
                    value={slowMovingDays}
                    onChange={(e) => setSlowMovingDays(e.target.value)}
                  />
                </div>
                <Button onClick={handleAnomalyScan} disabled={anomalyMutation.isPending}>
                  <Search className="size-4" />
                  {anomalyMutation.isPending ? 'Đang quét...' : 'Quét bất thường'}
                </Button>
              </CardContent>
            </Card>

            {anomalyMutation.error ? (
              <ErrorState
                message={normalizeApiError(anomalyMutation.error).message}
                code={normalizeApiError(anomalyMutation.error).code}
                onRetry={handleAnomalyScan}
              />
            ) : (
              <DataTable
                columns={anomalyColumns}
                rows={anomalyMutation.data?.anomalies ?? []}
                getRowId={(r) => `${r.anomaly_type}-${r.warehouse_id}-${r.product_id}`}
                isLoading={anomalyMutation.isPending}
                emptyTitle={
                  anomalyMutation.data
                    ? 'Không phát hiện bất thường'
                    : 'Chưa chạy quét bất thường'
                }
                emptyDescription={
                  anomalyMutation.data
                    ? 'Biến động tồn kho trong kỳ nằm trong ngưỡng bình thường.'
                    : 'Nhấn "Quét bất thường" để kiểm tra giao dịch và hàng chậm luân chuyển.'
                }
              />
            )}
          </TabsContent>
        )}

        {canAssistant && (
          <TabsContent value="assistant">
            <AssistantPanel warehouses={warehousesQuery.data?.items ?? []} />
          </TabsContent>
        )}

        {canHistory && (
          <TabsContent value="history" className="space-y-4">
            <DataTable
              columns={historyColumns}
              rows={historyQuery.data?.items ?? []}
              getRowId={(r) => r.id}
              isLoading={historyQuery.isLoading}
              errorMessage={
                historyQuery.error ? normalizeApiError(historyQuery.error).message : null
              }
              onRetry={() => historyQuery.refetch()}
              filterSlot={
                <select
                  value={historyType}
                  onChange={(e) => {
                    setHistoryType(e.target.value)
                    setHistoryPage(0)
                  }}
                  className={selectClass}
                >
                  <option value="">Tất cả loại AI</option>
                  <option value="DEMAND_FORECAST">DEMAND_FORECAST</option>
                  <option value="REORDER">REORDER</option>
                  <option value="ANOMALY">ANOMALY</option>
                </select>
              }
              page={historyQuery.data?.page ?? historyPage}
              size={historyQuery.data?.size ?? 15}
              totalElements={historyQuery.data?.totalElements ?? 0}
              totalPages={historyQuery.data?.totalPages ?? 1}
              onPageChange={setHistoryPage}
            />
          </TabsContent>
        )}
      </Tabs>
    </div>
  )
}
