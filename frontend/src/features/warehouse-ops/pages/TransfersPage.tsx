import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  CheckCircle2,
  Loader2,
  MoreHorizontal,
  PackageCheck,
  Plus,
  Send,
  Trash2,
  Truck,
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
import { formatDateTime, formatNumber } from '@/design-system/tokens'
import { listProductsApi } from '@/features/masterdata/api/masterdata.api'
import {
  approveTransferApi,
  cancelTransferApi,
  createTransferApi,
  dispatchTransferApi,
  listTransfersApi,
  receiveTransferApi,
  rejectTransferApi,
  submitTransferApi,
  type StockTransferItem,
  type StockTransferStatus,
} from '@/features/warehouse-ops/api/warehouseOps.api'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

const transferSchema = z
  .object({
    sourceWarehouseId: z.coerce.number().int().positive('Chọn kho nguồn'),
    destWarehouseId: z.coerce.number().int().positive('Chọn kho đích'),
    notes: z.string().trim().max(1000).optional(),
    items: z
      .array(
        z.object({
          productId: z.coerce.number().int().positive('Chọn sản phẩm'),
          requestedQuantity: z.coerce.number().gt(0, 'SL > 0'),
          lotNumber: z.string().trim().max(64).optional(),
        }),
      )
      .min(1, 'Cần ít nhất 1 sản phẩm'),
  })
  .refine((d) => d.sourceWarehouseId !== d.destWarehouseId, {
    message: 'Kho đích phải khác kho nguồn',
    path: ['destWarehouseId'],
  })

const receiveSchema = z.object({
  items: z.array(
    z
      .object({
        transferItemId: z.number(),
        productLabel: z.string(),
        remaining: z.number(),
        receivedQuantity: z.coerce.number().min(0, 'SL nhận >= 0'),
        damagedQuantity: z.coerce.number().min(0, 'SL hỏng >= 0').default(0),
      })
      .refine((i) => i.receivedQuantity + i.damagedQuantity > 0, {
        message: 'Tổng nhận + hỏng > 0',
        path: ['receivedQuantity'],
      })
      .refine((i) => i.receivedQuantity + i.damagedQuantity <= i.remaining, {
        message: 'Vượt quá lượng đang chuyển còn lại',
        path: ['receivedQuantity'],
      }),
  ),
})

type TransferFormValues = z.infer<typeof transferSchema>
type ReceiveFormValues = z.infer<typeof receiveSchema>

export function TransfersPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const currentUsername = useAuthStore((s) => s.user?.username)
  const canSubmit = hasPermission(PERMISSIONS.TRANSFER_SUBMIT)
  const canApprove = hasPermission(PERMISSIONS.TRANSFER_APPROVE)
  const canDispatch = hasPermission(PERMISSIONS.TRANSFER_DISPATCH)
  const canReceive = hasPermission(PERMISSIONS.TRANSFER_RECEIVE)
  const canCancel = hasPermission(PERMISSIONS.TRANSFER_CANCEL)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<StockTransferStatus | ''>('')
  const [createOpen, setCreateOpen] = useState(false)
  const [receiveTarget, setReceiveTarget] = useState<StockTransferItem | null>(null)
  const [rejectTarget, setRejectTarget] = useState<StockTransferItem | null>(null)
  const [rejectReason, setRejectReason] = useState('')
  const [confirmAction, setConfirmAction] = useState<{
    type: 'submit' | 'approve' | 'dispatch' | 'cancel'
    trf: StockTransferItem
  } | null>(null)

  const transfersQuery = useInfiniteSearch({
    queryKey: ['transfers', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listTransfersApi(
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
    resolver: zodResolver(transferSchema),
    defaultValues: {
      sourceWarehouseId: 0,
      destWarehouseId: 0,
      notes: '',
      items: [{ productId: 0, requestedQuantity: 1, lotNumber: '' }],
    },
  })
  const { fields, append, remove } = useFieldArray({ control: createForm.control, name: 'items' })

  const receiveForm = useForm({
    resolver: zodResolver(receiveSchema),
    defaultValues: { items: [] as ReceiveFormValues['items'] },
  })
  const { fields: receiveFields } = useFieldArray({ control: receiveForm.control, name: 'items' })

  useEffect(() => {
    if (receiveTarget) {
      receiveForm.reset({
        items: receiveTarget.items
          .filter((i) => i.remainingToReceive > 0)
          .map((i) => ({
            transferItemId: i.id,
            productLabel: `${i.productSku} — ${i.productName}`,
            remaining: i.remainingToReceive,
            receivedQuantity: i.remainingToReceive,
            damagedQuantity: 0,
          })),
      })
    }
  }, [receiveTarget, receiveForm])

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['transfers'] })
    void queryClient.invalidateQueries({ queryKey: ['inventory'] })
  }

  const createMutation = useMutation({
    mutationFn: (values: TransferFormValues) =>
      createTransferApi({
        sourceWarehouseId: values.sourceWarehouseId,
        destWarehouseId: values.destWarehouseId,
        notes: values.notes || undefined,
        items: values.items.map((i) => ({
          productId: i.productId,
          requestedQuantity: i.requestedQuantity,
          lotNumber: i.lotNumber || undefined,
        })),
      }),
    onSuccess: () => {
      toast.success('Đã tạo phiếu điều chuyển nháp')
      setCreateOpen(false)
      createForm.reset()
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const receiveMutation = useMutation({
    mutationFn: (values: ReceiveFormValues) =>
      receiveTransferApi(
        receiveTarget!.id,
        values.items.map((i) => ({
          transferItemId: i.transferItemId,
          receivedQuantity: i.receivedQuantity,
          damagedQuantity: i.damagedQuantity,
        })),
      ),
    onSuccess: () => {
      toast.success('Đã xác nhận nhận hàng điều chuyển tại kho đích')
      setReceiveTarget(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      trf,
    }: {
      type: 'submit' | 'approve' | 'dispatch' | 'cancel'
      trf: StockTransferItem
    }) => {
      if (type === 'submit') return submitTransferApi(trf.id)
      if (type === 'approve') return approveTransferApi(trf.id)
      if (type === 'dispatch') return dispatchTransferApi(trf.id)
      return cancelTransferApi(trf.id)
    },
    onSuccess: (_, vars) => {
      toast.success(`Đã thực hiện ${vars.type} điều chuyển kho`)
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const rejectMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      rejectTransferApi(id, reason),
    onSuccess: () => {
      toast.success('Đã từ chối phiếu điều chuyển')
      setRejectTarget(null)
      setRejectReason('')
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<StockTransferItem>[] = [
    {
      key: 'transferNumber',
      header: 'Số phiếu & Tuyến kho',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.transferNumber}</p>
          <p className="text-xs text-muted-foreground">
            {row.sourceWarehouseName} → {row.destWarehouseName}
          </p>
        </div>
      ),
    },
    {
      key: 'items',
      header: 'Số dòng hàng',
      render: (row) => <span className="text-xs tabular-nums">{row.items.length} sản phẩm</span>,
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
      className: 'text-right w-12',
      render: (row) => {
        const isCreator = row.createdBy === currentUsername || row.submittedBy === currentUsername
        return (
          <DropdownMenu>
            <DropdownMenuTrigger
              aria-label={`Thao tác ${row.transferNumber}`}
              className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
            >
              <MoreHorizontal className="size-4" />
            </DropdownMenuTrigger>
            <DropdownMenuContent>
              {row.status === 'DRAFT' && canSubmit && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'submit', trf: row })}>
                  <Send className="size-4 text-primary" />
                  Gửi phê duyệt
                </DropdownMenuItem>
              )}
              {row.status === 'PENDING' && canApprove && !isCreator && (
                <>
                  <DropdownMenuItem onClick={() => setConfirmAction({ type: 'approve', trf: row })}>
                    <CheckCircle2 className="size-4 text-success" />
                    Phê duyệt
                  </DropdownMenuItem>
                  <DropdownMenuItem destructive onClick={() => setRejectTarget(row)}>
                    <XCircle className="size-4" />
                    Từ chối
                  </DropdownMenuItem>
                </>
              )}
              {row.status === 'APPROVED' && canDispatch && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'dispatch', trf: row })}>
                  <Truck className="size-4 text-primary" />
                  Xuất khỏi kho nguồn
                </DropdownMenuItem>
              )}
              {(row.status === 'IN_TRANSIT' || row.status === 'PARTIALLY_RECEIVED') && canReceive && (
                <DropdownMenuItem onClick={() => setReceiveTarget(row)}>
                  <PackageCheck className="size-4 text-success" />
                  Nhận hàng tại kho đích
                </DropdownMenuItem>
              )}
              {(row.status === 'DRAFT' || row.status === 'PENDING' || row.status === 'APPROVED') &&
                canCancel && (
                  <DropdownMenuItem
                    destructive
                    onClick={() => setConfirmAction({ type: 'cancel', trf: row })}
                  >
                    <XCircle className="size-4" />
                    Hủy điều chuyển
                  </DropdownMenuItem>
                )}
            </DropdownMenuContent>
          </DropdownMenu>
        )
      },
    },
  ]

  const errObj = transfersQuery.error ? normalizeApiError(transfersQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Điều chuyển kho (Stock Transfer)"
        description="Luân chuyển hàng giữa các kho với hạch toán hàng đi đường (IN_TRANSIT) và hỗ trợ nhận từng phần."
        actions={
          <PermissionGate permission={PERMISSIONS.TRANSFER_CREATE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo phiếu điều chuyển
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={transfersQuery.items}
        getRowId={(r) => r.id}
        isLoading={transfersQuery.isLoading}
        isFetching={transfersQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void transfersQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm số phiếu điều chuyển..."
        filterSlot={
          <div className="w-48">
            <Select
              aria-label="Lọc trạng thái điều chuyển"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as StockTransferStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PENDING">PENDING</option>
              <option value="APPROVED">APPROVED</option>
              <option value="IN_TRANSIT">IN_TRANSIT</option>
              <option value="PARTIALLY_RECEIVED">PARTIALLY_RECEIVED</option>
              <option value="RECEIVED">RECEIVED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="CANCELLED">CANCELLED</option>
            </Select>
          </div>
        }
        totalElements={transfersQuery.totalElements}
        hasNextPage={transfersQuery.hasNextPage}
        isFetchingNextPage={transfersQuery.isFetchingNextPage}
        onLoadMore={() => void transfersQuery.fetchNextPage()}
      />

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Tạo phiếu điều chuyển kho</DialogTitle>
            <DialogDescription>Kho nguồn và kho đích phải khác nhau.</DialogDescription>
          </DialogHeader>
          <form
            onSubmit={createForm.handleSubmit((v) => createMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label>Kho nguồn</Label>
                <Select {...createForm.register('sourceWarehouseId')}>
                  <option value={0}>-- Chọn kho nguồn --</option>
                  {(warehousesQuery.data?.items ?? []).map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.code} — {w.name}
                    </option>
                  ))}
                </Select>
              </div>
              <div className="space-y-1.5">
                <Label>Kho đích</Label>
                <Select {...createForm.register('destWarehouseId')}>
                  <option value={0}>-- Chọn kho đích --</option>
                  {(warehousesQuery.data?.items ?? []).map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.code} — {w.name}
                    </option>
                  ))}
                </Select>
                {createForm.formState.errors.destWarehouseId && (
                  <p className="text-xs text-destructive">
                    {createForm.formState.errors.destWarehouseId.message}
                  </p>
                )}
              </div>
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <Label>Hàng điều chuyển</Label>
                <Button
                  type="button"
                  variant="outline"
                  size="xs"
                  onClick={() => append({ productId: 0, requestedQuantity: 1, lotNumber: '' })}
                >
                  <Plus className="size-3.5" />
                  Thêm dòng
                </Button>
              </div>
              <div className="max-h-52 space-y-2 overflow-y-auto rounded-lg border p-2.5">
                {fields.map((field, index) => (
                  <div
                    key={field.id}
                    className="grid items-start gap-2 sm:grid-cols-[1fr_110px_120px_36px]"
                  >
                    <Select {...createForm.register(`items.${index}.productId`)}>
                      <option value={0}>-- Sản phẩm --</option>
                      {(productsQuery.data?.items ?? []).map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.sku} — {p.name}
                        </option>
                      ))}
                    </Select>
                    <Input
                      type="number"
                      step="0.001"
                      min="0.001"
                      {...createForm.register(`items.${index}.requestedQuantity`)}
                    />
                    <Input placeholder="Số lô" {...createForm.register(`items.${index}.lotNumber`)} />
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
              <Label>Ghi chú</Label>
              <Textarea {...createForm.register('notes')} />
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={createMutation.isPending}>
                {createMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Tạo phiếu chuyển
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(receiveTarget)} onOpenChange={(o) => !o && setReceiveTarget(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Nhận hàng điều chuyển: {receiveTarget?.transferNumber}</DialogTitle>
            <DialogDescription>
              Hỗ trợ nhận một phần hoặc ghi nhận hư hỏng trên đường vận chuyển.
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={receiveForm.handleSubmit((v) => receiveMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="max-h-64 space-y-2.5 overflow-y-auto rounded-lg border p-3">
              {receiveFields.map((field, index) => (
                <div
                  key={field.id}
                  className="grid items-start gap-2 border-b pb-2 last:border-0 last:pb-0 sm:grid-cols-[1fr_120px_120px]"
                >
                  <div className="text-xs">
                    <p className="font-medium text-foreground">{field.productLabel}</p>
                    <p className="text-muted-foreground tabular-nums">
                      Còn chờ nhận: {formatNumber(field.remaining, 3)}
                    </p>
                  </div>
                  <div>
                    <Label className="text-[11px]">Thực nhận</Label>
                    <Input
                      type="number"
                      step="0.001"
                      min="0"
                      {...receiveForm.register(`items.${index}.receivedQuantity`)}
                    />
                    {receiveForm.formState.errors.items?.[index]?.receivedQuantity && (
                      <p className="text-[10px] text-destructive">
                        {receiveForm.formState.errors.items[index]?.receivedQuantity?.message}
                      </p>
                    )}
                  </div>
                  <div>
                    <Label className="text-[11px]">Hư hỏng / Mất</Label>
                    <Input
                      type="number"
                      step="0.001"
                      min="0"
                      {...receiveForm.register(`items.${index}.damagedQuantity`)}
                    />
                  </div>
                </div>
              ))}
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setReceiveTarget(null)}>
                Hủy
              </Button>
              <Button type="submit" disabled={receiveMutation.isPending}>
                {receiveMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Xác nhận nhận hàng
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(rejectTarget)} onOpenChange={(o) => !o && setRejectTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Từ chối phiếu {rejectTarget?.transferNumber}</DialogTitle>
            <DialogDescription>Nhập lý do từ chối.</DialogDescription>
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
        title={`Xác nhận ${confirmAction?.type?.toUpperCase() ?? ''} ${confirmAction?.trf.transferNumber ?? ''}?`}
        description="Cập nhật trạng thái điều chuyển kho."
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
