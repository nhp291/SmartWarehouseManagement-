import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Eye, Loader2, Plus, Send, Truck, XCircle } from 'lucide-react'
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
  cancelGoodsIssueApi,
  confirmGoodsIssueApi,
  createGoodsIssueApi,
  deliverGoodsIssueApi,
  listGoodsIssuesApi,
  listSalesOrdersApi,
  submitGoodsIssueApi,
  type GoodsIssueItem,
  type GoodsIssueStatus,
  type SalesOrderItem,
} from '@/features/sales/api/sales.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

const issueSchema = z.object({
  salesOrderId: z.coerce.number().int().positive('Chọn đơn bán hàng'),
  notes: z.string().trim().max(1000).optional(),
  items: z
    .array(
      z
        .object({
          soItemId: z.coerce.number().int().positive(),
          productLabel: z.string(),
          remaining: z.number(),
          lotNumber: z.string().trim().max(64).optional(),
          issuedQuantity: z.coerce.number().gt(0, 'SL xuất > 0'),
        })
        .refine((i) => i.issuedQuantity <= i.remaining, {
          message: 'Không vượt quá SL còn lại',
          path: ['issuedQuantity'],
        }),
    )
    .min(1, 'Cần ít nhất 1 dòng hàng'),
})

type IssueFormValues = z.infer<typeof issueSchema>

export function GoodsIssuesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canSubmit = hasPermission(PERMISSIONS.ISSUE_SUBMIT)
  const canConfirm = hasPermission(PERMISSIONS.ISSUE_CONFIRM)
  const canCancel = hasPermission(PERMISSIONS.ISSUE_CANCEL)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<GoodsIssueStatus | ''>('')
  const [createOpen, setCreateOpen] = useState(false)
  const [detailGi, setDetailGi] = useState<GoodsIssueItem | null>(null)
  const [confirmAction, setConfirmAction] = useState<{
    type: 'submit' | 'confirm' | 'deliver' | 'cancel'
    gi: GoodsIssueItem
  } | null>(null)

  const issuesQuery = useInfiniteSearch({
    queryKey: ['issues', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listGoodsIssuesApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const openSosQuery = useQuery({
    queryKey: ['sales', 'open-for-issue'],
    queryFn: async () => {
      const [approved, processing] = await Promise.all([
        listSalesOrdersApi({ status: 'APPROVED', page: 0, size: 50 }),
        listSalesOrdersApi({ status: 'PROCESSING', page: 0, size: 50 }),
      ])
      return [...approved.items, ...processing.items]
    },
    enabled: createOpen && hasPermission(PERMISSIONS.SALES_READ),
  })

  const form = useForm({
    resolver: zodResolver(issueSchema),
    defaultValues: { salesOrderId: 0, notes: '', items: [] as IssueFormValues['items'] },
  })
  const { fields } = useFieldArray({ control: form.control, name: 'items' })

  const handleSelectSo = (soId: number, sos: SalesOrderItem[]) => {
    form.setValue('salesOrderId', soId)
    const found = sos.find((s) => s.id === soId)
    if (!found) {
      form.setValue('items', [])
      return
    }
    form.setValue(
      'items',
      found.items
        .filter((i) => i.remainingQuantity > 0)
        .map((i) => ({
          soItemId: i.id,
          productLabel: `${i.productSku} — ${i.productName}`,
          remaining: i.remainingQuantity,
          lotNumber: '',
          issuedQuantity: i.remainingQuantity,
        })),
    )
  }

  useEffect(() => {
    if (!createOpen) {
      form.reset({ salesOrderId: 0, notes: '', items: [] })
    }
  }, [createOpen, form])

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['issues'] })
    void queryClient.invalidateQueries({ queryKey: ['sales'] })
    void queryClient.invalidateQueries({ queryKey: ['inventory'] })
  }

  const createMutation = useMutation({
    mutationFn: (values: IssueFormValues) =>
      createGoodsIssueApi({
        salesOrderId: values.salesOrderId,
        notes: values.notes || undefined,
        items: values.items.map((i) => ({
          soItemId: i.soItemId,
          lotNumber: i.lotNumber || undefined,
          issuedQuantity: i.issuedQuantity,
        })),
      }),
    onSuccess: () => {
      toast.success('Đã tạo phiếu xuất kho nháp')
      setCreateOpen(false)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      gi,
    }: {
      type: 'submit' | 'confirm' | 'deliver' | 'cancel'
      gi: GoodsIssueItem
    }) => {
      if (type === 'submit') return submitGoodsIssueApi(gi.id)
      if (type === 'confirm') return confirmGoodsIssueApi(gi.id)
      if (type === 'deliver') return deliverGoodsIssueApi(gi.id)
      return cancelGoodsIssueApi(gi.id)
    },
    onSuccess: (_, vars) => {
      const msgs = {
        submit: 'Đã gửi phiếu xuất chờ xác nhận',
        confirm: 'Đã xác nhận xuất kho & trừ tồn kho nguyên tử',
        deliver: 'Đã cập nhật trạng thái giao hàng thành công',
        cancel: 'Đã hủy phiếu xuất kho',
      }
      toast.success(msgs[vars.type])
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<GoodsIssueItem>[] = [
    {
      key: 'issueNumber',
      header: 'Phiếu xuất & SO',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.issueNumber}</p>
          <p className="text-xs text-muted-foreground">SO: {row.soNumber ?? `#${row.salesOrderId}`}</p>
        </div>
      ),
    },
    {
      key: 'warehouseName',
      header: 'Kho xuất',
      render: (row) => <span className="text-xs">{row.warehouseName}</span>,
    },
    {
      key: 'deliveryStatus',
      header: 'Giao vận',
      render: (row) => <StatusBadge status={row.deliveryStatus} />,
    },
    {
      key: 'status',
      header: 'Trạng thái phiếu',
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
          <Button variant="ghost" size="icon-xs" onClick={() => setDetailGi(row)}>
            <Eye className="size-3.5" />
          </Button>
          {row.status === 'DRAFT' && canSubmit && (
            <Button
              variant="outline"
              size="xs"
              onClick={() => setConfirmAction({ type: 'submit', gi: row })}
            >
              <Send className="size-3" />
              Gửi duyệt
            </Button>
          )}
          {(row.status === 'DRAFT' || row.status === 'PENDING') && canConfirm && (
            <Button size="xs" onClick={() => setConfirmAction({ type: 'confirm', gi: row })}>
              <CheckCircle2 className="size-3" />
              Xuất kho
            </Button>
          )}
          {row.status === 'CONFIRMED' && row.deliveryStatus !== 'DELIVERED' && canConfirm && (
            <Button
              variant="outline"
              size="xs"
              onClick={() => setConfirmAction({ type: 'deliver', gi: row })}
            >
              <Truck className="size-3" />
              Đã giao
            </Button>
          )}
          {row.status !== 'CONFIRMED' && row.status !== 'CANCELLED' && canCancel && (
            <Button
              variant="ghost"
              size="icon-xs"
              onClick={() => setConfirmAction({ type: 'cancel', gi: row })}
            >
              <XCircle className="size-3.5 text-destructive" />
            </Button>
          )}
        </div>
      ),
    },
  ]

  const errObj = issuesQuery.error ? normalizeApiError(issuesQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Phiếu xuất kho (Goods Issue)"
        description="Chuẩn bị hàng từ đơn bán đã duyệt, xác nhận xuất kho (tiêu thụ giữ chỗ) và cập nhật giao vận."
        actions={
          <PermissionGate permission={PERMISSIONS.ISSUE_CREATE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo phiếu xuất kho
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={issuesQuery.items}
        getRowId={(r) => r.id}
        isLoading={issuesQuery.isLoading}
        isFetching={issuesQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void issuesQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm mã phiếu xuất..."
        filterSlot={
          <div className="w-44">
            <Select
              aria-label="Lọc trạng thái phiếu xuất"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as GoodsIssueStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PENDING">PENDING</option>
              <option value="CONFIRMED">CONFIRMED</option>
              <option value="CANCELLED">CANCELLED</option>
            </Select>
          </div>
        }
        totalElements={issuesQuery.totalElements}
        hasNextPage={issuesQuery.hasNextPage}
        isFetchingNextPage={issuesQuery.isFetchingNextPage}
        onLoadMore={() => void issuesQuery.fetchNextPage()}
      />

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Tạo phiếu xuất kho từ đơn bán (SO)</DialogTitle>
            <DialogDescription>
              Chỉ đơn bán APPROVED hoặc PROCESSING mới được lập phiếu xuất.
            </DialogDescription>
          </DialogHeader>
          <form
            onSubmit={form.handleSubmit((v) => createMutation.mutate(v))}
            className="space-y-4"
            noValidate
          >
            <div className="space-y-1.5">
              <Label>Đơn bán hàng (SO)</Label>
              <Select
                value={String(form.watch('salesOrderId'))}
                onChange={(e) => handleSelectSo(Number(e.target.value), openSosQuery.data ?? [])}
              >
                <option value="0">-- Chọn đơn bán hàng --</option>
                {(openSosQuery.data ?? []).map((so) => (
                  <option key={so.id} value={so.id}>
                    {so.soNumber} — {so.customerName} ({so.warehouseName})
                  </option>
                ))}
              </Select>
            </div>

            {fields.length > 0 && (
              <div className="max-h-64 space-y-2.5 overflow-y-auto rounded-lg border p-3">
                {fields.map((field, index) => (
                  <div
                    key={field.id}
                    className="grid items-start gap-2 border-b pb-2 last:border-0 last:pb-0 sm:grid-cols-[1fr_110px_130px]"
                  >
                    <div className="text-xs">
                      <p className="font-medium text-foreground">{field.productLabel}</p>
                      <p className="text-muted-foreground tabular-nums">
                        Còn lại: {formatNumber(field.remaining, 3)}
                      </p>
                    </div>
                    <div>
                      <Input
                        type="number"
                        step="0.001"
                        min="0.001"
                        {...form.register(`items.${index}.issuedQuantity`)}
                      />
                      {form.formState.errors.items?.[index]?.issuedQuantity && (
                        <p className="text-[10px] text-destructive">
                          {form.formState.errors.items[index]?.issuedQuantity?.message}
                        </p>
                      )}
                    </div>
                    <Input placeholder="Số lô (tùy chọn)" {...form.register(`items.${index}.lotNumber`)} />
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
                Tạo phiếu xuất
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(detailGi)} onOpenChange={(o) => !o && setDetailGi(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <div className="flex items-center gap-2">
              <DialogTitle>Chi tiết phiếu xuất: {detailGi?.issueNumber}</DialogTitle>
              {detailGi && <StatusBadge status={detailGi.status} />}
            </div>
            <DialogDescription>
              SO: {detailGi?.soNumber} · Kho: {detailGi?.warehouseName}
            </DialogDescription>
          </DialogHeader>
          {detailGi && (
            <div className="overflow-hidden rounded-lg border text-xs">
              <table className="w-full text-left">
                <thead className="bg-muted/50 text-[11px] uppercase text-muted-foreground">
                  <tr>
                    <th className="px-3 py-2">Sản phẩm</th>
                    <th className="px-3 py-2 text-right">Yêu cầu</th>
                    <th className="px-3 py-2 text-right">Thực xuất</th>
                    <th className="px-3 py-2">Số lô</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {detailGi.items.map((item) => (
                    <tr key={item.id}>
                      <td className="px-3 py-2">
                        <p className="font-medium">{item.productName}</p>
                        <p className="font-mono text-[11px] text-muted-foreground">
                          {item.productSku}
                        </p>
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums">
                        {formatNumber(item.requestedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right font-semibold tabular-nums text-primary">
                        {formatNumber(item.issuedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-muted-foreground">{item.lotNumber ?? '—'}</td>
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
        title={`Xác nhận ${confirmAction?.type?.toUpperCase() ?? ''} ${confirmAction?.gi.issueNumber ?? ''}?`}
        description={
          confirmAction?.type === 'confirm'
            ? 'Xác nhận xuất kho sẽ trừ tồn kho nguyên tử và ghi nhận Stock Movement.'
            : 'Cập nhật trạng thái phiếu xuất kho.'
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
