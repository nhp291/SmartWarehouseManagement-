import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  CheckCircle2,
  ClipboardEdit,
  FilePlus2,
  Loader2,
  Play,
  Plus,
  XCircle,
} from 'lucide-react'
import { useFieldArray, useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { formatDateTime, formatNumber } from '@/design-system/tokens'
import { listProductsApi } from '@/features/masterdata/api/masterdata.api'
import {
  cancelStocktakeApi,
  completeStocktakeApi,
  createStocktakeApi,
  listStocktakesApi,
  recordStocktakeCountsApi,
  requestStocktakeAdjustmentApi,
  startStocktakeApi,
  type StocktakeItem,
  type StocktakeStatus,
} from '@/features/warehouse-ops/api/warehouseOps.api'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

const createStocktakeSchema = z.object({
  warehouseId: z.coerce.number().int().positive('Chọn kho kiểm kê'),
  notes: z.string().trim().max(1000).optional(),
  productIds: z.array(z.number()).min(1, 'Chọn ít nhất 1 sản phẩm'),
})

const countsSchema = z.object({
  counts: z.array(
    z.object({
      stocktakeItemId: z.number(),
      productLabel: z.string(),
      systemQuantity: z.number(),
      countedQuantity: z.coerce.number().min(0, 'SL đếm >= 0'),
      varianceReason: z.string().trim().max(500).optional(),
    }),
  ),
})

type CreateStocktakeValues = z.infer<typeof createStocktakeSchema>
type CountsFormValues = z.infer<typeof countsSchema>

export function StocktakesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canManage = hasPermission(PERMISSIONS.STOCKTAKE_MANAGE)
  const canComplete = hasPermission(PERMISSIONS.STOCKTAKE_COMPLETE)
  const canCreateAdj = hasPermission(PERMISSIONS.ADJUSTMENT_CREATE)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<StocktakeStatus | ''>('')
  const [createOpen, setCreateOpen] = useState(false)
  const [countTarget, setCountTarget] = useState<StocktakeItem | null>(null)
  const [confirmAction, setConfirmAction] = useState<{
    type: 'start' | 'complete' | 'requestAdj' | 'cancel'
    st: StocktakeItem
  } | null>(null)

  const stocktakesQuery = useInfiniteSearch({
    queryKey: ['stocktakes', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listStocktakesApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const warehousesQuery = useQuery({
    queryKey: ['warehouses', 'active-options'],
    queryFn: () => listWarehousesApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: createOpen && hasPermission(PERMISSIONS.WAREHOUSE_READ),
  })

  const productsQuery = useQuery({
    queryKey: ['products', 'active-options'],
    queryFn: () => listProductsApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: createOpen && hasPermission(PERMISSIONS.PRODUCT_READ),
  })

  const createForm = useForm({
    resolver: zodResolver(createStocktakeSchema),
    defaultValues: { warehouseId: 0, notes: '', productIds: [] as number[] },
  })

  const countsForm = useForm({
    resolver: zodResolver(countsSchema),
    defaultValues: { counts: [] as CountsFormValues['counts'] },
  })
  const { fields: countFields } = useFieldArray({ control: countsForm.control, name: 'counts' })

  useEffect(() => {
    if (countTarget) {
      countsForm.reset({
        counts: countTarget.items.map((i) => ({
          stocktakeItemId: i.id,
          productLabel: `${i.productSku} — ${i.productName}`,
          systemQuantity: i.systemQuantity,
          countedQuantity: i.countedQuantity ?? i.systemQuantity,
          varianceReason: i.varianceReason ?? '',
        })),
      })
    }
  }, [countTarget, countsForm])

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['stocktakes'] })
    void queryClient.invalidateQueries({ queryKey: ['adjustments'] })
  }

  const createMutation = useMutation({
    mutationFn: (values: CreateStocktakeValues) =>
      createStocktakeApi({
        warehouseId: values.warehouseId,
        notes: values.notes || undefined,
        items: values.productIds.map((productId) => ({ productId })),
      }),
    onSuccess: () => {
      toast.success('Đã tạo đợt kiểm kê (đã chụp số lượng hệ thống)')
      setCreateOpen(false)
      createForm.reset({ warehouseId: 0, notes: '', productIds: [] })
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const countsMutation = useMutation({
    mutationFn: (values: CountsFormValues) =>
      recordStocktakeCountsApi(
        countTarget!.id,
        values.counts.map((c) => ({
          stocktakeItemId: c.stocktakeItemId,
          countedQuantity: c.countedQuantity,
          varianceReason: c.varianceReason || undefined,
        })),
      ),
    onSuccess: () => {
      toast.success('Đã ghi nhận số đếm thực tế (chưa làm thay đổi tồn kho)')
      setCountTarget(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      st,
    }: {
      type: 'start' | 'complete' | 'requestAdj' | 'cancel'
      st: StocktakeItem
    }) => {
      if (type === 'start') return startStocktakeApi(st.id)
      if (type === 'complete') return completeStocktakeApi(st.id)
      if (type === 'requestAdj') return requestStocktakeAdjustmentApi(st.id)
      return cancelStocktakeApi(st.id)
    },
    onSuccess: (_, vars) => {
      const msgs = {
        start: 'Đã bắt đầu đợt kiểm kê',
        complete: 'Đã hoàn tất kiểm kê',
        requestAdj: 'Đã tạo phiếu yêu cầu điều chỉnh từ chênh lệch kiểm kê',
        cancel: 'Đã hủy đợt kiểm kê',
      }
      toast.success(msgs[vars.type])
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<StocktakeItem>[] = [
    {
      key: 'stocktakeNumber',
      header: 'Mã kiểm kê & Kho',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.stocktakeNumber}</p>
          <p className="text-xs text-muted-foreground">{row.warehouseName}</p>
        </div>
      ),
    },
    {
      key: 'items',
      header: 'Số mặt hàng',
      render: (row) => (
        <span className="text-xs font-medium tabular-nums">{row.items.length} dòng</span>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: 'createdAt',
      header: 'Ngày tạo',
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">
          {formatDateTime(row.createdAt)}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          {row.status === 'DRAFT' && canManage && (
            <Button
              variant="outline"
              size="xs"
              onClick={() => setConfirmAction({ type: 'start', st: row })}
            >
              <Play className="size-3" />
              Bắt đầu
            </Button>
          )}
          {row.status === 'IN_PROGRESS' && canManage && (
            <Button variant="outline" size="xs" onClick={() => setCountTarget(row)}>
              <ClipboardEdit className="size-3" />
              Nhập số đếm
            </Button>
          )}
          {row.status === 'IN_PROGRESS' && canComplete && (
            <Button
              size="xs"
              onClick={() => setConfirmAction({ type: 'complete', st: row })}
            >
              <CheckCircle2 className="size-3" />
              Hoàn tất
            </Button>
          )}
          {row.status === 'COMPLETED' && canCreateAdj && (
            <Button
              variant="outline"
              size="xs"
              onClick={() => setConfirmAction({ type: 'requestAdj', st: row })}
            >
              <FilePlus2 className="size-3" />
              Tạo điều chỉnh
            </Button>
          )}
          {row.status !== 'COMPLETED' && row.status !== 'CANCELLED' && canComplete && (
            <Button
              variant="ghost"
              size="icon-xs"
              onClick={() => setConfirmAction({ type: 'cancel', st: row })}
            >
              <XCircle className="size-3.5 text-destructive" />
            </Button>
          )}
        </div>
      ),
    },
  ]

  const errObj = stocktakesQuery.error ? normalizeApiError(stocktakesQuery.error) : null
  const selectedProdIds = createForm.watch('productIds')

  const toggleProd = (id: number) => {
    const next = selectedProdIds.includes(id)
      ? selectedProdIds.filter((x) => x !== id)
      : [...selectedProdIds, id]
    createForm.setValue('productIds', next, { shouldValidate: true })
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="Kiểm kê kho (Stocktake)"
        description="Ghi nhận số đếm thực tế, tính chênh lệch so với sổ sách và gửi yêu cầu điều chỉnh chờ duyệt."
        actions={
          <PermissionGate permission={PERMISSIONS.STOCKTAKE_MANAGE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo đợt kiểm kê
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={stocktakesQuery.items}
        getRowId={(r) => r.id}
        isLoading={stocktakesQuery.isLoading}
        isFetching={stocktakesQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void stocktakesQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm mã kiểm kê..."
        filterSlot={
          <div className="w-44">
            <Select
              aria-label="Lọc trạng thái kiểm kê"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as StocktakeStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="IN_PROGRESS">IN_PROGRESS</option>
              <option value="COMPLETED">COMPLETED</option>
              <option value="CANCELLED">CANCELLED</option>
            </Select>
          </div>
        }
        totalElements={stocktakesQuery.totalElements}
        hasNextPage={stocktakesQuery.hasNextPage}
        isFetchingNextPage={stocktakesQuery.isFetchingNextPage}
        onLoadMore={() => void stocktakesQuery.fetchNextPage()}
      />

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader>
            <DialogTitle>Tạo đợt kiểm kê kho</DialogTitle>
            <DialogDescription>
              Hệ thống sẽ chụp tồn kho hiện tại làm mốc so sánh; không làm thay đổi tồn kho khi đếm.
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={createForm.handleSubmit((v) => createMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="space-y-1.5">
              <Label>Kho kiểm kê</Label>
              <Select {...createForm.register('warehouseId')}>
                <option value={0}>-- Chọn kho --</option>
                {(warehousesQuery.data?.items ?? []).map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.code} — {w.name}
                  </option>
                ))}
              </Select>
              {createForm.formState.errors.warehouseId && (
                <p className="text-xs text-destructive">
                  {createForm.formState.errors.warehouseId.message}
                </p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label>Chọn sản phẩm kiểm kê ({selectedProdIds.length} đã chọn)</Label>
              <div className="max-h-48 space-y-1.5 overflow-y-auto rounded-lg border p-3">
                {(productsQuery.data?.items ?? []).map((p) => (
                  <label
                    key={p.id}
                    className="flex cursor-pointer items-center gap-2 text-xs"
                  >
                    <input
                      type="checkbox"
                      checked={selectedProdIds.includes(p.id)}
                      onChange={() => toggleProd(p.id)}
                      className="size-4 accent-primary"
                    />
                    <span className="font-mono font-medium">{p.sku}</span>
                    <span className="text-muted-foreground">{p.name}</span>
                  </label>
                ))}
              </div>
              {createForm.formState.errors.productIds && (
                <p className="text-xs text-destructive">
                  {createForm.formState.errors.productIds.message}
                </p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label>Ghi chú</Label>
              <Textarea {...createForm.register('notes')} />
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={createMutation.isPending}>
                {createMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Tạo đợt kiểm kê
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(countTarget)} onOpenChange={(o) => !o && setCountTarget(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Ghi nhận số đếm: {countTarget?.stocktakeNumber}</DialogTitle>
            <DialogDescription>
              Nhập số lượng kiểm đếm thực tế và lý do nếu phát sinh chênh lệch.
            </DialogDescription>
          </DialogHeader>

          <form
            onSubmit={countsForm.handleSubmit((v) => countsMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="max-h-72 space-y-2.5 overflow-y-auto rounded-lg border p-3">
              {countFields.map((field, index) => (
                <div
                  key={field.id}
                  className="grid items-start gap-2 border-b pb-2 last:border-0 last:pb-0 sm:grid-cols-[1fr_110px_180px]"
                >
                  <div className="text-xs">
                    <p className="font-medium text-foreground">{field.productLabel}</p>
                    <p className="text-muted-foreground tabular-nums">
                      Hệ thống: {formatNumber(field.systemQuantity, 3)}
                    </p>
                  </div>
                  <Input
                    type="number"
                    step="0.001"
                    min="0"
                    {...countsForm.register(`counts.${index}.countedQuantity`)}
                  />
                  <Input
                    placeholder="Lý do chênh lệch"
                    {...countsForm.register(`counts.${index}.varianceReason`)}
                  />
                </div>
              ))}
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCountTarget(null)}>
                Hủy
              </Button>
              <Button type="submit" disabled={countsMutation.isPending}>
                {countsMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Lưu số đếm
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(confirmAction)}
        onOpenChange={(open) => !open && setConfirmAction(null)}
        title={`Xác nhận thao tác trên ${confirmAction?.st.stocktakeNumber ?? ''}?`}
        description="Cập nhật trạng thái đợt kiểm kê kho."
        confirmLabel="Xác nhận"
        destructive={confirmAction?.type === 'cancel'}
        loading={workflowMutation.isPending}
        onConfirm={() => {
          if (confirmAction) workflowMutation.mutate(confirmAction)
        }}
      />
    </div>
  )
}
