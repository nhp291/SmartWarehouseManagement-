import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { FileScan, History, Info, Sliders, Sparkles } from 'lucide-react'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { formatDateTime, formatNumber } from '@/design-system/tokens'
import { listProductsApi } from '@/features/masterdata/api/masterdata.api'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import { listAiHistoryApi, type AiHistoryItem } from '../api/ai.api'
import { AiOverviewPanel } from '../components/AiOverviewPanel'
import { AlertsPanel } from '../components/AlertsPanel'
import { AssistantPanel } from '../components/AssistantPanel'
import { ForecastPanel } from '../components/ForecastPanel'
import { ReceiptOcrPanel } from '../components/ReceiptOcrPanel'
import { ReorderPanel } from '../components/ReorderPanel'
import { SupplyChainIntelligencePanel } from '../components/SupplyChainIntelligencePanel'
import { WhatIfSimulatorPanel } from '../components/WhatIfSimulatorPanel'

const selectClass =
  'h-9 rounded-lg border border-input bg-background px-2.5 text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/30'

export function AiAnalyticsPage() {
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canForecast = hasPermission(PERMISSIONS.AI_FORECAST_READ)
  const canReorder = hasPermission(PERMISSIONS.AI_REORDER_READ)
  const canAnomaly = hasPermission(PERMISSIONS.AI_ANOMALY_READ)
  const canAssistant = hasPermission(PERMISSIONS.AI_ASSISTANT_ASK)
  const canHistory = canForecast || canReorder || canAnomaly

  const [searchParams] = useSearchParams()
  const initialTab = searchParams.get('tab') || 'overview'
  const initialSubTab = (searchParams.get('subtab') as 'expiry' | 'rebalancing' | 'suppliers' | 'abcxyz' | 'shrinkage' | null) ?? 'expiry'
  const [tab, setTab] = useState(initialTab)
  const [historyType, setHistoryType] = useState('')
  const [historyPage, setHistoryPage] = useState(0)

  useEffect(() => {
    const paramTab = searchParams.get('tab')
    if (paramTab) setTab(paramTab)
  }, [searchParams])

  const canReadProducts = hasPermission(PERMISSIONS.PRODUCT_READ)
  const canReadWarehouses = hasPermission(PERMISSIONS.WAREHOUSE_READ)

  const productsQuery = useQuery({
    queryKey: ['ai', 'ref-products'],
    queryFn: () => listProductsApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canForecast && canReadProducts,
  })

  const warehousesQuery = useQuery({
    queryKey: ['ai', 'ref-warehouses'],
    queryFn: () => listWarehousesApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canReadWarehouses,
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
          SP #{r.productId ?? '—'} · Kho #{r.warehouseId ?? 'Toàn phạm vi'}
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
        eyebrow="INTELLIGENT SUPPLY CHAIN"
        title="AI Analytics & Assistant"
        description="Tổng quan cảnh báo, trợ lý hỏi đáp tiếng Việt theo RBAC, dự báo nhu cầu đa mô hình và gợi ý tái đặt hàng tránh đặt trùng."
      />

      <div className="flex items-start gap-2.5 rounded-xl border border-info/30 bg-info/10 px-4 py-3 text-xs text-foreground">
        <Info className="mt-0.5 size-4 shrink-0 text-info" />
        <p>
          AI chỉ thực hiện phân tích, dự báo và đưa ra khuyến nghị từ dữ liệu thực tế qua Backend; AI không tự động tạo/duyệt đơn mua, đơn bán hay chỉnh sửa sổ cái tồn kho.
        </p>
      </div>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList className="flex-wrap">
          <TabsTrigger value="overview">Tổng quan AI</TabsTrigger>
          {canAssistant && <TabsTrigger value="assistant">Trợ lý AI</TabsTrigger>}
          {canForecast && <TabsTrigger value="forecast">Dự báo nhu cầu</TabsTrigger>}
          {canReorder && <TabsTrigger value="reorder">Gợi ý nhập hàng</TabsTrigger>}
          {canAnomaly && <TabsTrigger value="anomalies">Cảnh báo tồn kho</TabsTrigger>}
          {canHistory && (
            <TabsTrigger value="intelligence" className="gap-1.5">
              <Sparkles className="size-3.5" />
              Phân tích chuyên sâu
            </TabsTrigger>
          )}
          {(canForecast || canReorder) && (
            <TabsTrigger value="whatif" className="gap-1.5">
              <Sliders className="size-3.5" />
              Mô phỏng What-If
            </TabsTrigger>
          )}
          {canAssistant && (
            <TabsTrigger value="ocr" className="gap-1.5">
              <FileScan className="size-3.5" />
              OCR Phiếu nhập
            </TabsTrigger>
          )}
          {canHistory && (
            <TabsTrigger value="history" className="gap-1.5">
              <History className="size-3.5" />
              Lịch sử AI
            </TabsTrigger>
          )}
        </TabsList>

        <TabsContent value="overview">
          <AiOverviewPanel
            onNavigateTab={setTab}
            canViewAlerts={canAnomaly}
            canViewReorder={canReorder}
            canViewForecast={canForecast}
          />
        </TabsContent>

        {canAssistant && (
          <TabsContent value="assistant">
            <AssistantPanel warehouses={warehousesQuery.data?.items ?? []} />
          </TabsContent>
        )}

        {canForecast && (
          <TabsContent value="forecast">
            <ForecastPanel
              products={productsQuery.data?.items ?? []}
              warehouses={warehousesQuery.data?.items ?? []}
            />
          </TabsContent>
        )}

        {canReorder && (
          <TabsContent value="reorder">
            <ReorderPanel warehouses={warehousesQuery.data?.items ?? []} />
          </TabsContent>
        )}

        {canAnomaly && (
          <TabsContent value="anomalies">
            <AlertsPanel warehouses={warehousesQuery.data?.items ?? []} />
          </TabsContent>
        )}

        {canHistory && (
          <TabsContent value="intelligence">
            <SupplyChainIntelligencePanel
              warehouses={warehousesQuery.data?.items ?? []}
              initialSubTab={initialSubTab}
            />
          </TabsContent>
        )}

        {(canForecast || canReorder) && (
          <TabsContent value="whatif">
            <WhatIfSimulatorPanel warehouses={warehousesQuery.data?.items ?? []} />
          </TabsContent>
        )}

        {canAssistant && (
          <TabsContent value="ocr">
            <ReceiptOcrPanel />
          </TabsContent>
        )}

        {canHistory && (
          <TabsContent value="history">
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
                  <option value="">Tất cả loại phân tích</option>
                  <option value="FORECAST">FORECAST</option>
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
