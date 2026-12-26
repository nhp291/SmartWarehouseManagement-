import { useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Loader2, MoreHorizontal, Plus, Send, ShieldCheck, Trash2, XCircle } from 'lucide-react'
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
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { formatDateTime } from '@/design-system/tokens'
import { listProductsApi } from '@/features/masterdata/api/masterdata.api'
import {
  approveAdjustmentApi,
  cancelAdjustmentApi,
  confirmAdjustmentApi,
  createAdjustmentApi,
  listAdjustmentsApi,
  rejectAdjustmentApi,
  submitAdjustmentApi,
  type StockAdjustmentItem,
  type StockAdjustmentStatus,
} from '@/features/warehouse-ops/api/warehouseOps.api'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

const adjustmentSchema = z.object({
  warehouseId: z.coerce.number().int().positive('Chọn kho'),
  reason: z.string().trim().min(1, 'Nhập lý do điều chỉnh').max(500),
  evidenceNote: z.string().trim().max(1000).optional(),
  items: z
    .array(
      z.object({
        productId: z.coerce.number().int().positive('Chọn sản phẩm'),
        quantityDelta: z.coerce
          .number()
          .refine((val) => val !== 0, 'Chênh lệch phải khác 0 (+ tăng / - giảm)'),
        unitCost: z.coerce.number().min(0, 'Giá vốn >= 0').optional(),
        reason: z.string().trim().max(500).optional(),
      }),
    )
    .min(1, 'Cần ít nhất 1 dòng điều chỉnh'),
})

type AdjustmentFormValues = z.infer<typeof adjustmentSchema>

export function AdjustmentsPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const currentUsername = useAuthStore((s) => s.user?.username)
  const canCreate = hasPermission(PERMISSIONS.ADJUSTMENT_CREATE)
  const canApprove = hasPermission(PERMISSIONS.ADJUSTMENT_APPROVE)
  const canConfirm = hasPermission(PERMISSIONS.ADJUSTMENT_CONFIRM)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<StockAdjustmentStatus | ''>('')
  const [createOpen, setCreateOpen] = useState(false)
  const [rejectTarget, setRejectTarget] = useState<StockAdjustmentItem | null>(null)
  const [rejectReason, setRejectReason] = useState('')
  const [confirmAction, setConfirmAction] = useState<{
    type: 'submit' | 'approve' | 'confirm' | 'cancel'
    adj: StockAdjustmentItem
  } | null>(null)

  const adjustmentsQuery = useInfiniteSearch({
    queryKey: ['adjustments', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listAdjustmentsApi(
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

  const form = useForm({
    resolver: zodResolver(adjustmentSchema),
    defaultValues: {
      warehouseId: 0,
      reason: '',
      evidenceNote: '',
      items: [{ productId: 0, quantityDelta: 1, unitCost: 0, reason: '' }],
    },
  })
  const { fields, append, remove } = useFieldArray({ control: form.control, name: 'items' })

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['adjustments'] })
    void queryClient.invalidateQueries({ queryKey: ['inventory'] })
  }

  const createMutation = useMutation({
    mutationFn: (values: AdjustmentFormValues) =>
      createAdjustmentApi({
        warehouseId: values.warehouseId,
        reason: values.reason,
        evidenceNote: values.evidenceNote || undefined,
        items: values.items.map((i) => ({
          productId: i.productId,
          quantityDelta: i.quantityDelta,
          unitCost: i.unitCost,
          reason: i.reason || undefined,
        })),
      }),
    onSuccess: () => {
      toast.success('Đã tạo yêu cầu điều chỉnh tồn kho nháp')
      setCreateOpen(false)
      form.reset()
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      adj,
    }: {
      type: 'submit' | 'approve' | 'confirm' | 'cancel'
      adj: StockAdjustmentItem
    }) => {
      if (type === 'submit') return submitAdjustmentApi(adj.id)
      if (type === 'approve') return approveAdjustmentApi(adj.id)
      if (type === 'confirm') return confirmAdjustmentApi(adj.id)
      return cancelAdjustmentApi(adj.id)
    },
    onSuccess: (_, vars) => {
      toast.success(`Đã thực hiện ${vars.type} điều chỉnh kho`)
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const rejectMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      rejectAdjustmentApi(id, reason),
    onSuccess: () => {
      toast.success('Đã từ chối yêu cầu điều chỉnh')
      setRejectTarget(null)
      setRejectReason('')
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<StockAdjustmentItem>[] = [
    {
      key: 'adjustmentNumber',
      header: 'Số phiếu & Kho',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.adjustmentNumber}</p>
          <p className="text-xs text-muted-foreground">{row.warehouseName}</p>
        </div>
      ),
    },
    {
      key: 'reason',
      header: 'Lý do',
      render: (row) => <p className="max-w-xs truncate text-xs">{row.reason}</p>,
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: 'createdAt',
      header: 'Người tạo / Ngày tạo',
      render: (row) => (
        <div className="text-xs">
          <p>{row.createdBy}</p>
          <p className="text-muted-foreground tabular-nums">{formatDateTime(row.createdAt)}</p>
        </div>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right w-12',
      render: (row) => {
        const isCreator = row.createdBy === currentUsername || row.submittedBy === currentUsername
        return (
          <DropdownMenu>
            <DropdownMenuTrigger
              aria-label={`Thao tác ${row.adjustmentNumber}`}
              className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
            >
              <MoreHorizontal className="size-4" />
            </DropdownMenuTrigger>
            <DropdownMenuContent>
              {row.status === 'DRAFT' && canCreate && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'submit', adj: row })}>
                  <Send className="size-4 text-primary" />
                  Gửi phê duyệt
                </DropdownMenuItem>
              )}
              {row.status === 'PENDING' && canApprove && !isCreator && (
                <>
                  <DropdownMenuItem onClick={() => setConfirmAction({ type: 'approve', adj: row })}>
                    <ShieldCheck className="size-4 text-success" />
                    Phê duyệt
                  </DropdownMenuItem>
                  <DropdownMenuItem destructive onClick={() => setRejectTarget(row)}>
                    <XCircle className="size-4" />
                    Từ chối
                  </DropdownMenuItem>
                </>
              )}
              {row.status === 'APPROVED' && canConfirm && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'confirm', adj: row })}>
                  <CheckCircle2 className="size-4 text-success" />
                  Xác nhận ghi sổ kho
                </DropdownMenuItem>
              )}
              {row.status !== 'CONFIRMED' && row.status !== 'CANCELLED' && canCreate && (
                <DropdownMenuItem
                  destructive
                  onClick={() => setConfirmAction({ type: 'cancel', adj: row })}
                >
                  <XCircle className="size-4" />
                  Hủy phiếu
                </DropdownMenuItem>
              )}
            </DropdownMenuContent>
          </DropdownMenu>
        )
      },
    },
  ]

  const errObj = adjustmentsQuery.error ? normalizeApiError(adjustmentsQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Điều chỉnh tồn kho (Stock Adjustment)"
        description="Tăng/giảm tồn kho theo phê duyệt maker-checker; chỉ ghi nhận Stock Movement sau khi xác nhận."
        actions={
          <PermissionGate permission={PERMISSIONS.ADJUSTMENT_CREATE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo điều chỉnh kho
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={adjustmentsQuery.items}
        getRowId={(r) => r.id}
        isLoading={adjustmentsQuery.isLoading}
        isFetching={adjustmentsQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void adjustmentsQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm số phiếu điều chỉnh..."
        filterSlot={
          <div className="w-44">
            <Select
              aria-label="Lọc trạng thái điều chỉnh"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as StockAdjustmentStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PENDING">PENDING</option>
              <option value="APPROVED">APPROVED</option>
              <option value="CONFIRMED">CONFIRMED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="CANCELLED">CANCELLED</option>
            </Select>
          </div>
        }
        totalElements={adjustmentsQuery.totalElements}
        hasNextPage={adjustmentsQuery.hasNextPage}
        isFetchingNextPage={adjustmentsQuery.isFetchingNextPage}
        onLoadMore={() => void adjustmentsQuery.fetchNextPage()}
      />

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Tạo yêu cầu điều chỉnh tồn kho</DialogTitle>
            <DialogDescription>
              Dùng số dương (+) để điều chỉnh tăng hoặc số âm (-) để điều chỉnh giảm.
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={form.handleSubmit((v) => createMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="space-y-1.5">
              <Label>Kho điều chỉnh</Label>
              <Select {...form.register('warehouseId')}>
                <option value={0}>-- Chọn kho --</option>
                {(warehousesQuery.data?.items ?? []).map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.code} — {w.name}
                  </option>
                ))}
              </Select>
              {form.formState.errors.warehouseId && (
                <p className="text-xs text-destructive">
                  {form.formState.errors.warehouseId.message}
                </p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label>Lý do điều chỉnh</Label>
              <Input placeholder="Ví dụ: Hư hỏng kiểm kê định kỳ" {...form.register('reason')} />
              {form.formState.errors.reason && (
                <p className="text-xs text-destructive">{form.formState.errors.reason.message}</p>
              )}
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <Label>Chi tiết điều chỉnh</Label>
                <Button
                  type="button"
                  variant="outline"
                  size="xs"
                  onClick={() => append({ productId: 0, quantityDelta: 1, unitCost: 0, reason: '' })}
                >
                  <Plus className="size-3.5" />
                  Thêm dòng
                </Button>
              </div>
              <div className="max-h-52 space-y-2 overflow-y-auto rounded-lg border p-2.5">
                {fields.map((field, index) => (
                  <div
                    key={field.id}
                    className="grid items-start gap-2 sm:grid-cols-[1fr_110px_110px_36px]"
                  >
                    <Select {...form.register(`items.${index}.productId`)}>
                      <option value={0}>-- Sản phẩm --</option>
                      {(productsQuery.data?.items ?? []).map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.sku} — {p.name}
                        </option>
                      ))}
                    </Select>
                    <div>
                      <Input
                        type="number"
                        step="0.001"
                        placeholder="+/- SL"
                        {...form.register(`items.${index}.quantityDelta`)}
                      />
                      {form.formState.errors.items?.[index]?.quantityDelta && (
                        <p className="text-[10px] text-destructive">
                          {form.formState.errors.items[index]?.quantityDelta?.message}
                        </p>
                      )}
                    </div>
                    <Input
                      type="number"
                      step="0.01"
                      min="0"
                      placeholder="Đơn giá"
                      {...form.register(`items.${index}.unitCost`)}
                    />
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      disabled={fields.length <= 1}
                      onClick={() => remove(index)}
                    >
                      <Trash2 className="size-3.5 text-destructive" />
                    </Button>
                  </div>
                ))}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label>Chứng từ / Ghi chú bổ sung</Label>
              <Textarea {...form.register('evidenceNote')} />
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={createMutation.isPending}>
                {createMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Tạo yêu cầu
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(rejectTarget)} onOpenChange={(o) => !o && setRejectTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Từ chối phiếu {rejectTarget?.adjustmentNumber}</DialogTitle>
            <DialogDescription>Nhập lý do từ chối yêu cầu điều chỉnh.</DialogDescription>
          </DialogHeader>
          <Textarea
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            placeholder="Lý do từ chối..."
          />
          <DialogFooter>
            <Button variant="outline" onClick={() => setRejectTarget(null)}>
              Hủy
            </Button>
            <Button
              variant="destructive"
              disabled={rejectMutation.isPending}
              onClick={() => {
                if (rejectTarget) {
                  rejectMutation.mutate({ id: rejectTarget.id, reason: rejectReason })
                }
              }}
            >
              Xác nhận từ chối
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(confirmAction)}
        onOpenChange={(open) => !open && setConfirmAction(null)}
        title={`Xác nhận ${confirmAction?.type?.toUpperCase() ?? ''} ${confirmAction?.adj.adjustmentNumber ?? ''}?`}
        description="Cập nhật trạng thái điều chỉnh tồn kho."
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
