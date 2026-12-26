import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Eye, Loader2, Plus, Send, XCircle } from 'lucide-react'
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
import {
  cancelGoodsReceiptApi,
  confirmGoodsReceiptApi,
  createGoodsReceiptApi,
  listGoodsReceiptsApi,
  listPurchaseOrdersApi,
  submitGoodsReceiptApi,
  type GoodsReceiptItem,
  type GoodsReceiptStatus,
  type PurchaseOrderItem,
} from '@/features/purchase/api/purchase.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

const receiptSchema = z.object({
  purchaseOrderId: z.coerce.number().int().positive('Chọn đơn mua hàng'),
  notes: z.string().trim().max(1000).optional(),
  items: z
    .array(
      z
        .object({
          poItemId: z.coerce.number().int().positive(),
          productLabel: z.string(),
          remaining: z.number(),
          lotNumber: z.string().trim().max(64).optional(),
          expiryDate: z.string().optional(),
          receivedQuantity: z.coerce.number().min(0, 'SL nhận >= 0'),
          shortageQuantity: z.coerce.number().min(0, 'SL thiếu >= 0').default(0),
          damagedQuantity: z.coerce.number().min(0, 'SL hỏng >= 0').default(0),
          conditionNotes: z.string().trim().max(500).optional(),
        })
        .refine((i) => i.receivedQuantity <= i.remaining, {
          message: 'Không được vượt quá số lượng còn lại',
          path: ['receivedQuantity'],
        })
        .refine(
          (i) => i.receivedQuantity + i.shortageQuantity + i.damagedQuantity > 0,
          {
            message: 'Tổng nhận + thiếu + hỏng phải > 0',
            path: ['receivedQuantity'],
          },
        ),
    )
    .min(1, 'Cần ít nhất 1 dòng hàng'),
})

type ReceiptFormValues = z.infer<typeof receiptSchema>

export function GoodsReceiptsPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canSubmit = hasPermission(PERMISSIONS.RECEIPT_SUBMIT)
  const canConfirm = hasPermission(PERMISSIONS.RECEIPT_CONFIRM)
  const canCancel = hasPermission(PERMISSIONS.RECEIPT_CANCEL)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<GoodsReceiptStatus | ''>('')
  const [createOpen, setCreateOpen] = useState(false)
  const [detailGr, setDetailGr] = useState<GoodsReceiptItem | null>(null)
  const [confirmAction, setConfirmAction] = useState<{
    type: 'submit' | 'confirm' | 'cancel'
    gr: GoodsReceiptItem
  } | null>(null)

  const receiptsQuery = useInfiniteSearch({
    queryKey: ['receipts', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listGoodsReceiptsApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const openPosQuery = useQuery({
    queryKey: ['purchases', 'open-for-receipt'],
    queryFn: async () => {
      const [approved, partial] = await Promise.all([
        listPurchaseOrdersApi({ status: 'APPROVED', page: 0, size: 50 }),
        listPurchaseOrdersApi({ status: 'PARTIALLY_RECEIVED', page: 0, size: 50 }),
      ])
      return [...approved.items, ...partial.items]
    },
    enabled: createOpen && hasPermission(PERMISSIONS.PURCHASE_READ),
  })

  const form = useForm({
    resolver: zodResolver(receiptSchema),
    defaultValues: { purchaseOrderId: 0, notes: '', items: [] as ReceiptFormValues['items'] },
  })
  const { fields } = useFieldArray({ control: form.control, name: 'items' })

  const handleSelectPo = (poId: number, pos: PurchaseOrderItem[]) => {
    form.setValue('purchaseOrderId', poId)
    const found = pos.find((p) => p.id === poId)
    if (!found) {
      form.setValue('items', [])
      return
    }
    const openLines = found.items
      .filter((i) => i.remainingQuantity > 0)
      .map((i) => ({
        poItemId: i.id,
        productLabel: `${i.productSku} — ${i.productName}`,
        remaining: i.remainingQuantity,
        lotNumber: '',
        expiryDate: '',
        receivedQuantity: i.remainingQuantity,
        shortageQuantity: 0,
        damagedQuantity: 0,
        conditionNotes: '',
      }))
    form.setValue('items', openLines)
  }

  useEffect(() => {
    if (!createOpen) {
      form.reset({ purchaseOrderId: 0, notes: '', items: [] })
    }
  }, [createOpen, form])

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['receipts'] })
    void queryClient.invalidateQueries({ queryKey: ['purchases'] })
    void queryClient.invalidateQueries({ queryKey: ['inventory'] })
  }

  const createMutation = useMutation({
    mutationFn: (values: ReceiptFormValues) =>
      createGoodsReceiptApi({
        purchaseOrderId: values.purchaseOrderId,
        notes: values.notes || undefined,
        items: values.items.map((i) => ({
          poItemId: i.poItemId,
          lotNumber: i.lotNumber || undefined,
          expiryDate: i.expiryDate || undefined,
          receivedQuantity: i.receivedQuantity,
          shortageQuantity: i.shortageQuantity,
          damagedQuantity: i.damagedQuantity,
          conditionNotes: i.conditionNotes || undefined,
        })),
      }),
    onSuccess: () => {
      toast.success('Đã tạo phiếu nhập kho nháp')
      setCreateOpen(false)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      gr,
    }: {
      type: 'submit' | 'confirm' | 'cancel'
      gr: GoodsReceiptItem
    }) => {
      if (type === 'submit') return submitGoodsReceiptApi(gr.id)
      if (type === 'confirm') return confirmGoodsReceiptApi(gr.id)
      return cancelGoodsReceiptApi(gr.id)
    },
    onSuccess: (_, vars) => {
      const msgs = {
        submit: 'Đã gửi phiếu nhập chờ quản lý kho xác nhận',
        confirm: 'Đã xác nhận nhập kho và cập nhật tồn kho nguyên tử',
        cancel: 'Đã hủy phiếu nhập kho',
      }
      toast.success(msgs[vars.type])
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<GoodsReceiptItem>[] = [
    {
      key: 'receiptNumber',
      header: 'Phiếu nhập & PO',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.receiptNumber}</p>
          <p className="text-xs text-muted-foreground">PO: {row.poNumber ?? `#${row.purchaseOrderId}`}</p>
        </div>
      ),
    },
    {
      key: 'warehouseName',
      header: 'Kho nhận',
      render: (row) => <span className="text-xs">{row.warehouseName}</span>,
    },
    {
      key: 'receivedBy',
      header: 'Người kiểm / Xác nhận',
      render: (row) => (
        <div className="text-xs">
          <p>Kiểm: {row.receivedBy ?? '—'}</p>
          <p className="text-muted-foreground">Duyệt: {row.confirmedBy ?? '—'}</p>
        </div>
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
          <Button variant="ghost" size="icon-xs" onClick={() => setDetailGr(row)}>
            <Eye className="size-3.5" />
          </Button>
          {row.status === 'DRAFT' && canSubmit && (
            <Button
              variant="outline"
              size="xs"
              onClick={() => setConfirmAction({ type: 'submit', gr: row })}
            >
              <Send className="size-3" />
              Gửi duyệt
            </Button>
          )}
          {(row.status === 'DRAFT' || row.status === 'PENDING') && canConfirm && (
            <Button
              size="xs"
              onClick={() => setConfirmAction({ type: 'confirm', gr: row })}
            >
              <CheckCircle2 className="size-3" />
              Xác nhận nhập
            </Button>
          )}
          {row.status !== 'CONFIRMED' && row.status !== 'CANCELLED' && canCancel && (
            <Button
              variant="ghost"
              size="icon-xs"
              onClick={() => setConfirmAction({ type: 'cancel', gr: row })}
            >
              <XCircle className="size-3.5 text-destructive" />
            </Button>
          )}
        </div>
      ),
    },
  ]

  const errObj = receiptsQuery.error ? normalizeApiError(receiptsQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Phiếu nhập kho (Goods Receipt)"
        description="Kiểm đếm thực nhận, hàng thiếu/hỏng từ đơn mua đã duyệt và cập nhật tồn kho nguyên tử."
        actions={
          <PermissionGate permission={PERMISSIONS.RECEIPT_CREATE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo phiếu nhập kho
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={receiptsQuery.items}
        getRowId={(r) => r.id}
        isLoading={receiptsQuery.isLoading}
        isFetching={receiptsQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void receiptsQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm mã phiếu nhập..."
        filterSlot={
          <div className="w-44">
            <Select
              aria-label="Lọc trạng thái phiếu nhập"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as GoodsReceiptStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PENDING">PENDING</option>
              <option value="CONFIRMED">CONFIRMED</option>
              <option value="CANCELLED">CANCELLED</option>
            </Select>
          </div>
        }
        totalElements={receiptsQuery.totalElements}
        hasNextPage={receiptsQuery.hasNextPage}
        isFetchingNextPage={receiptsQuery.isFetchingNextPage}
        onLoadMore={() => void receiptsQuery.fetchNextPage()}
      />

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-3xl">
          <DialogHeader>
            <DialogTitle>Tạo phiếu nhập kho từ đơn mua (PO)</DialogTitle>
            <DialogDescription>
              Chỉ đơn mua APPROVED hoặc PARTIALLY_RECEIVED mới được lập phiếu nhập.
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={form.handleSubmit((v) => createMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="space-y-1.5">
              <Label>Đơn mua hàng (PO)</Label>
              <Select
                value={String(form.watch('purchaseOrderId'))}
                onChange={(e) => handleSelectPo(Number(e.target.value), openPosQuery.data ?? [])}
              >
                <option value="0">-- Chọn đơn mua hàng --</option>
                {(openPosQuery.data ?? []).map((po) => (
                  <option key={po.id} value={po.id}>
                    {po.poNumber} — {po.supplierName} ({po.warehouseName})
                  </option>
                ))}
              </Select>
            </div>

            {fields.length > 0 && (
              <div className="max-h-64 space-y-2.5 overflow-y-auto rounded-lg border p-3">
                {fields.map((field, index) => (
                  <div key={field.id} className="space-y-2 border-b pb-2.5 last:border-0 last:pb-0">
                    <div className="flex items-center justify-between text-xs font-medium">
                      <span>{field.productLabel}</span>
                      <span className="text-muted-foreground tabular-nums">
                        Còn lại: {formatNumber(field.remaining, 3)}
                      </span>
                    </div>
                    <div className="grid gap-2 sm:grid-cols-5">
                      <div>
                        <Label className="text-[11px]">Thực nhận</Label>
                        <Input
                          type="number"
                          step="0.001"
                          min="0"
                          {...form.register(`items.${index}.receivedQuantity`)}
                        />
                        {form.formState.errors.items?.[index]?.receivedQuantity && (
                          <p className="text-[10px] text-destructive">
                            {form.formState.errors.items[index]?.receivedQuantity?.message}
                          </p>
                        )}
                      </div>
                      <div>
                        <Label className="text-[11px]">Thiếu</Label>
                        <Input
                          type="number"
                          step="0.001"
                          min="0"
                          {...form.register(`items.${index}.shortageQuantity`)}
                        />
                      </div>
                      <div>
                        <Label className="text-[11px]">Hư hỏng</Label>
                        <Input
                          type="number"
                          step="0.001"
                          min="0"
                          {...form.register(`items.${index}.damagedQuantity`)}
                        />
                      </div>
                      <div>
                        <Label className="text-[11px]">Số lô</Label>
                        <Input placeholder="LOT-..." {...form.register(`items.${index}.lotNumber`)} />
                      </div>
                      <div>
                        <Label className="text-[11px]">Hạn dùng</Label>
                        <Input type="date" {...form.register(`items.${index}.expiryDate`)} />
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}

            <div className="space-y-1.5">
              <Label>Ghi chú</Label>
              <Textarea {...form.register('notes')} />
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" disabled={createMutation.isPending || fields.length === 0}>
                {createMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Tạo phiếu nhập
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(detailGr)} onOpenChange={(o) => !o && setDetailGr(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <div className="flex items-center gap-2">
              <DialogTitle>Chi tiết phiếu nhập: {detailGr?.receiptNumber}</DialogTitle>
              {detailGr && <StatusBadge status={detailGr.status} />}
            </div>
            <DialogDescription>
              PO: {detailGr?.poNumber} · Kho: {detailGr?.warehouseName}
            </DialogDescription>
          </DialogHeader>
          {detailGr && (
            <div className="overflow-hidden rounded-lg border text-xs">
              <table className="w-full text-left">
                <thead className="bg-muted/50 text-[11px] uppercase text-muted-foreground">
                  <tr>
                    <th className="px-3 py-2">Sản phẩm</th>
                    <th className="px-3 py-2 text-right">Thực nhận</th>
                    <th className="px-3 py-2 text-right">Thiếu</th>
                    <th className="px-3 py-2 text-right">Hỏng</th>
                    <th className="px-3 py-2">Lô / HSD</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {detailGr.items.map((item) => (
                    <tr key={item.id}>
                      <td className="px-3 py-2">
                        <p className="font-medium">{item.productName}</p>
                        <p className="font-mono text-[11px] text-muted-foreground">
                          {item.productSku}
                        </p>
                      </td>
                      <td className="px-3 py-2 text-right font-semibold tabular-nums text-success">
                        {formatNumber(item.receivedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums">
                        {formatNumber(item.shortageQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums text-destructive">
                        {formatNumber(item.damagedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-muted-foreground">
                        {item.lotNumber ?? '—'} {item.expiryDate ? `· ${item.expiryDate}` : ''}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(confirmAction)}
        onOpenChange={(open) => !open && setConfirmAction(null)}
        title={`Xác nhận ${confirmAction?.type?.toUpperCase() ?? ''} ${confirmAction?.gr.receiptNumber ?? ''}?`}
        description={
          confirmAction?.type === 'confirm'
            ? 'Xác nhận phiếu nhập sẽ cộng tồn kho thực tế và ghi nhận bút toán Stock Movement trong cùng giao dịch.'
            : 'Cập nhật trạng thái phiếu nhập kho.'
        }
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
