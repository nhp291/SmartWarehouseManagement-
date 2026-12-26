import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { ArrowLeftRight, Boxes, Clock, Layers, ShieldAlert } from 'lucide-react'
import { cn } from 'cn'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Card, CardContent, CardDescription, CardHeader } from '@/components/ui/card'
import { Select } from '@/components/ui/select'
import { formatCurrency, formatDateTime, formatNumber } from '@/design-system/tokens'
import { fetchWarehouseOptions } from '@/features/dashboard/api/dashboard.api'
import {
  fetchInventoryValuationApi,
  fetchStockSummaryApi,
  listExpiringStockApi,
  listStockBalancesApi,
  listStockMovementsApi,
  type MovementType,
  type StockBalanceItem,
  type StockMovementItem,
  type StockSummaryItem,
} from '@/features/inventory/api/inventory.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

type InventoryTab = 'summary' | 'balances' | 'movements' | 'expiring'

export function InventoryPage() {
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canViewValuation = hasPermission(PERMISSIONS.INVENTORY_VALUATION_READ)
  const canViewWarehouses = hasPermission(PERMISSIONS.WAREHOUSE_READ)

  const [tab, setTab] = useState<InventoryTab>('summary')
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [warehouseId, setWarehouseId] = useState('')
  const [stockFilter, setStockFilter] = useState<'all' | 'low' | 'out'>('all')
  const [movementType, setMovementType] = useState<MovementType | ''>('')
  const [expiringDays, setExpiringDays] = useState(30)

  const selectedWhId = warehouseId ? Number(warehouseId) : undefined

  const warehousesQuery = useQuery({
    queryKey: ['warehouses', 'options'],
    queryFn: fetchWarehouseOptions,
    enabled: canViewWarehouses,
  })

  const valuationQuery = useQuery({
    queryKey: ['inventory', 'valuation', selectedWhId],
    queryFn: () => fetchInventoryValuationApi(selectedWhId),
    enabled: canViewValuation,
  })

  const summaryQuery = useQuery({
    queryKey: ['inventory', 'summary', { keyword: debouncedKeyword.trim(), selectedWhId, stockFilter }],
    queryFn: ({ signal }) =>
      fetchStockSummaryApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          warehouseId: selectedWhId,
          lowStockOnly: stockFilter === 'low',
          outOfStockOnly: stockFilter === 'out',
        },
        signal,
      ),
    placeholderData: keepPreviousData,
    staleTime: 60_000,
    enabled: tab === 'summary',
  })

  const balancesQuery = useInfiniteSearch({
    queryKey: ['inventory', 'balances', { keyword: debouncedKeyword.trim(), selectedWhId, stockFilter }],
    queryFn: ({ page, size, signal }) =>
      listStockBalancesApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          warehouseId: selectedWhId,
          lowStockOnly: stockFilter === 'low',
          outOfStockOnly: stockFilter === 'out',
          page,
          size,
        },
        signal,
      ),
    enabled: tab === 'balances',
  })

  const movementsQuery = useInfiniteSearch({
    queryKey: ['inventory', 'movements', { selectedWhId, movementType }],
    queryFn: ({ page, size, signal }) =>
      listStockMovementsApi(
        {
          warehouseId: selectedWhId,
          movementType,
          page,
          size,
        },
        signal,
      ),
    enabled: tab === 'movements',
  })

  const expiringQuery = useQuery({
    queryKey: ['inventory', 'expiring', expiringDays],
    queryFn: () => listExpiringStockApi(expiringDays),
    enabled: tab === 'expiring',
  })

  const summaryColumns: readonly DataTableColumn<StockSummaryItem>[] = [
    {
      key: 'productSku',
      header: 'Sản phẩm',
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.productName}</p>
          <p className="font-mono text-xs text-muted-foreground">{row.productSku}</p>
        </div>
      ),
    },
    {
      key: 'totalOnHand',
      header: 'Thực tồn',
      render: (row) => (
        <span className="font-semibold tabular-nums">{formatNumber(row.totalOnHand, 3)}</span>
      ),
    },
    {
      key: 'totalReserved',
      header: 'Đang giữ (SO)',
      render: (row) => (
        <span className="text-muted-foreground tabular-nums">{formatNumber(row.totalReserved, 3)}</span>
      ),
    },
    {
      key: 'totalAvailable',
      header: 'Khả dụng',
      render: (row) => (
        <span className="font-semibold text-primary tabular-nums">
          {formatNumber(row.totalAvailable, 3)}
        </span>
      ),
    },
    {
      key: 'totalInTransit',
      header: 'Đang chuyển kho',
      render: (row) => (
        <span className="text-muted-foreground tabular-nums">{formatNumber(row.totalInTransit, 3)}</span>
      ),
    },
    {
      key: 'totalValue',
      header: 'Giá trị ước tính',
      render: (row) => (
        <span className="tabular-nums">{formatCurrency(row.totalValue)}</span>
      ),
    },
    {
      key: 'status',
      header: 'Tình trạng',
      render: (row) =>
        row.outOfStock ? (
          <StatusBadge status="OUT_OF_STOCK" tone="danger" label="Hết hàng" />
        ) : row.lowStock ? (
          <StatusBadge status="LOW_STOCK" tone="warning" label="Tồn thấp" />
        ) : (
          <StatusBadge status="ACTIVE" tone="success" label="Ổn định" />
        ),
    },
  ]

  const balanceColumns: readonly DataTableColumn<StockBalanceItem>[] = [
    {
      key: 'productSku',
      header: 'Sản phẩm',
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.productName}</p>
          <p className="font-mono text-xs text-muted-foreground">{row.productSku}</p>
        </div>
      ),
    },
    {
      key: 'warehouseName',
      header: 'Kho / Lô / Hạn dùng',
      render: (row) => (
        <div className="text-xs">
          <p className="font-medium text-foreground">
            {row.warehouseCode} — {row.warehouseName}
          </p>
          <p className="text-muted-foreground">
            {row.lotNumber ? `Lô: ${row.lotNumber}` : 'Không phân lô'}
            {row.expiryDate ? ` · HSD: ${row.expiryDate}` : ''}
          </p>
        </div>
      ),
    },
    {
      key: 'quantityOnHand',
      header: 'On hand / Available',
      render: (row) => (
        <div className="text-xs tabular-nums">
          <p className="font-semibold text-foreground">Tồn: {formatNumber(row.quantityOnHand, 3)}</p>
          <p className="text-primary">Khả dụng: {formatNumber(row.quantityAvailable, 3)}</p>
        </div>
      ),
    },
    {
      key: 'averageUnitCost',
      header: 'Giá vốn BQ',
      render: (row) => (
        <span className="text-xs tabular-nums">{formatCurrency(row.averageUnitCost)}</span>
      ),
    },
    {
      key: 'lastMovementAt',
      header: 'Biến động cuối',
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">
          {formatDateTime(row.lastMovementAt)}
        </span>
      ),
    },
  ]

  const movementColumns: readonly DataTableColumn<StockMovementItem>[] = [
    {
      key: 'movementCode',
      header: 'Mã bút toán',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.movementCode}</p>
          <p className="text-[11px] text-muted-foreground">
            {row.referenceType} · {row.referenceCode}
          </p>
        </div>
      ),
    },
    {
      key: 'productSku',
      header: 'Sản phẩm / Kho',
      render: (row) => (
        <div className="text-xs">
          <p className="font-medium text-foreground">
            {row.productSku} — {row.productName}
          </p>
          <p className="text-muted-foreground">{row.warehouseCode}</p>
        </div>
      ),
    },
    {
      key: 'movementType',
      header: 'Loại biến động',
      render: (row) => <StatusBadge status={row.movementType} />,
    },
    {
      key: 'quantityDelta',
      header: 'Thay đổi (Trước → Sau)',
      render: (row) => (
        <div className="text-xs tabular-nums">
          <span
            className={cn(
              'font-semibold',
              row.quantityDelta >= 0 ? 'text-success' : 'text-destructive',
            )}
          >
            {row.quantityDelta > 0 ? '+' : ''}
            {formatNumber(row.quantityDelta, 3)}
          </span>
          <p className="text-muted-foreground">
            {formatNumber(row.balanceBefore, 3)} → {formatNumber(row.balanceAfter, 3)}
          </p>
        </div>
      ),
    },
    {
      key: 'performedBy',
      header: 'Người thực hiện',
      render: (row) => (
        <div className="text-xs">
          <p className="font-medium text-foreground">{row.performedBy}</p>
          <p className="text-muted-foreground tabular-nums">{formatDateTime(row.movementAt)}</p>
        </div>
      ),
    },
  ]

  const warehouseSelect = canViewWarehouses ? (
    <div className="w-44">
      <Select
        aria-label="Lọc theo kho"
        value={warehouseId}
        onChange={(e) => setWarehouseId(e.target.value)}
      >
        <option value="">Tất cả kho</option>
        {(warehousesQuery.data ?? []).map((w) => (
          <option key={w.id} value={w.id}>
            {w.code} — {w.name}
          </option>
        ))}
      </Select>
    </div>
  ) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý tồn kho & Sổ cái"
        description="Theo dõi số dư khả dụng, tồn giữ chỗ, hàng đi đường và lịch sử biến động bất biến (không cho phép sửa tay)."
      />

      {canViewValuation && valuationQuery.data && (
        <div className="grid gap-4 sm:grid-cols-3">
          <Card>
            <CardHeader className="pb-1">
              <CardDescription>Tổng giá trị tồn kho</CardDescription>
            </CardHeader>
            <CardContent>
              <p className="text-2xl font-semibold tabular-nums">
                {formatCurrency(valuationQuery.data.totalValuation)}
              </p>
            </CardContent>
          </Card>
          <Card>
            <CardHeader className="pb-1">
              <CardDescription>Số SKU đang có tồn</CardDescription>
            </CardHeader>
            <CardContent>
              <p className="text-2xl font-semibold tabular-nums">
                {formatNumber(valuationQuery.data.totalSkusInStock)}
              </p>
            </CardContent>
          </Card>
          <Card>
            <CardHeader className="pb-1">
              <CardDescription>Số kho lưu trữ giá trị</CardDescription>
            </CardHeader>
            <CardContent>
              <p className="text-2xl font-semibold tabular-nums">
                {valuationQuery.data.byWarehouse.length}
              </p>
            </CardContent>
          </Card>
        </div>
      )}

      <div className="flex flex-wrap items-center gap-1 rounded-xl border bg-card p-1 w-fit">
        {(
          [
            { id: 'summary', label: 'Tổng hợp tồn kho', icon: Boxes },
            { id: 'balances', label: 'Chi tiết vị trí & Lô', icon: Layers },
            { id: 'movements', label: 'Sổ cái biến động', icon: ArrowLeftRight },
            { id: 'expiring', label: 'Sắp hết hạn', icon: Clock },
          ] as const
        ).map((item) => {
          const Icon = item.icon
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setTab(item.id)}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition-colors',
                tab === item.id
                  ? 'bg-primary text-primary-foreground'
                  : 'text-muted-foreground hover:text-foreground',
              )}
            >
              <Icon className="size-3.5" />
              {item.label}
            </button>
          )
        })}
      </div>

      {tab === 'summary' && (
        <DataTable
          columns={summaryColumns}
          rows={summaryQuery.data ?? []}
          getRowId={(r) => r.productId}
          isLoading={summaryQuery.isLoading}
          isFetching={summaryQuery.isFetching}
          errorMessage={summaryQuery.error ? normalizeApiError(summaryQuery.error).message : null}
          onRetry={() => void summaryQuery.refetch()}
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm SKU hoặc tên sản phẩm..."
          filterSlot={
            <>
              {warehouseSelect}
              <div className="w-40">
                <Select
                  aria-label="Lọc mức tồn"
                  value={stockFilter}
                  onChange={(e) => setStockFilter(e.target.value as 'all' | 'low' | 'out')}
                >
                  <option value="all">Tất cả mức tồn</option>
                  <option value="low">Tồn thấp</option>
                  <option value="out">Hết hàng</option>
                </Select>
              </div>
            </>
          }
        />
      )}

      {tab === 'balances' && (
        <DataTable
          columns={balanceColumns}
          rows={balancesQuery.items}
          getRowId={(r) => r.id}
          isLoading={balancesQuery.isLoading}
          isFetching={balancesQuery.isFetching}
          errorMessage={balancesQuery.error ? normalizeApiError(balancesQuery.error).message : null}
          onRetry={() => void balancesQuery.refetch()}
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm SKU, tên, số lô..."
          filterSlot={warehouseSelect}
          totalElements={balancesQuery.totalElements}
          hasNextPage={balancesQuery.hasNextPage}
          isFetchingNextPage={balancesQuery.isFetchingNextPage}
          onLoadMore={() => void balancesQuery.fetchNextPage()}
        />
      )}

      {tab === 'movements' && (
        <DataTable
          columns={movementColumns}
          rows={movementsQuery.items}
          getRowId={(r) => r.id}
          isLoading={movementsQuery.isLoading}
          isFetching={movementsQuery.isFetching}
          errorMessage={
            movementsQuery.error ? normalizeApiError(movementsQuery.error).message : null
          }
          onRetry={() => void movementsQuery.refetch()}
          filterSlot={
            <>
              {warehouseSelect}
              <div className="w-44">
                <Select
                  aria-label="Loại biến động"
                  value={movementType}
                  onChange={(e) => setMovementType(e.target.value as MovementType | '')}
                >
                  <option value="">Tất cả loại</option>
                  <option value="INBOUND_RECEIPT">INBOUND_RECEIPT</option>
                  <option value="OUTBOUND_ISSUE">OUTBOUND_ISSUE</option>
                  <option value="ADJUSTMENT_IN">ADJUSTMENT_IN</option>
                  <option value="ADJUSTMENT_OUT">ADJUSTMENT_OUT</option>
                  <option value="TRANSFER_IN">TRANSFER_IN</option>
                  <option value="TRANSFER_OUT">TRANSFER_OUT</option>
                </Select>
              </div>
            </>
          }
          totalElements={movementsQuery.totalElements}
          hasNextPage={movementsQuery.hasNextPage}
          isFetchingNextPage={movementsQuery.isFetchingNextPage}
          onLoadMore={() => void movementsQuery.fetchNextPage()}
        />
      )}

      {tab === 'expiring' && (
        <DataTable
          columns={balanceColumns}
          rows={expiringQuery.data ?? []}
          getRowId={(r) => r.id}
          isLoading={expiringQuery.isLoading}
          errorMessage={expiringQuery.error ? normalizeApiError(expiringQuery.error).message : null}
          onRetry={() => void expiringQuery.refetch()}
          filterSlot={
            <div className="flex items-center gap-2 text-xs text-muted-foreground">
              <ShieldAlert className="size-4 text-warning" />
              <span>Cảnh báo hết hạn trong:</span>
              <div className="w-32">
                <Select
                  aria-label="Số ngày sắp hết hạn"
                  value={String(expiringDays)}
                  onChange={(e) => setExpiringDays(Number(e.target.value))}
                >
                  <option value="15">15 ngày</option>
                  <option value="30">30 ngày</option>
                  <option value="60">60 ngày</option>
                  <option value="90">90 ngày</option>
                </Select>
              </div>
            </div>
          }
          emptyTitle="Không có lô hàng sắp hết hạn"
          emptyDescription={`Không phát hiện lô hàng nào hết hạn trong vòng ${expiringDays} ngày tới.`}
        />
      )}
    </div>
  )
}
