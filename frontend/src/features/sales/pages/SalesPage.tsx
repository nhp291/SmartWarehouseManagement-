import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  CheckCheck,
  CheckCircle2,
  Eye,
  Loader2,
  MoreHorizontal,
  Pencil,
  Plus,
  Send,
  Trash2,
  XCircle,
} from 'lucide-react'
import { toast } from 'sonner'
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
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { formatCurrency } from '@/design-system/tokens'
import { listProductsApi } from '@/features/masterdata/api/masterdata.api'
import { listPartnersApi } from '@/features/partners/api/partners.api'
import {
  approveSalesOrderApi,
  cancelSalesOrderApi,
  completeSalesOrderApi,
  createSalesOrderApi,
  deleteSalesOrderApi,
  listSalesOrdersApi,
  rejectSalesOrderApi,
  submitSalesOrderApi,
  updateSalesOrderApi,
  type SalesOrderItem,
  type SalesOrderStatus,
} from '@/features/sales/api/sales.api'
import {
  SalesOrderDetailDialog,
  SalesOrderFormDialog,
  type SalesOrderFormValues,
} from '@/features/sales/components/SalesOrderDialogs'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function SalesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const currentUsername = useAuthStore((s) => s.user?.username)

  const canCreate = hasPermission(PERMISSIONS.SALES_CREATE)
  const canSubmit = hasPermission(PERMISSIONS.SALES_SUBMIT)
  const canApprove = hasPermission(PERMISSIONS.SALES_APPROVE)
  const canCancel = hasPermission(PERMISSIONS.SALES_CANCEL)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<SalesOrderStatus | ''>('')

  const [formOpen, setFormOpen] = useState(false)
  const [editingSo, setEditingSo] = useState<SalesOrderItem | null>(null)
  const [detailSo, setDetailSo] = useState<SalesOrderItem | null>(null)
  const [rejectSo, setRejectSo] = useState<SalesOrderItem | null>(null)
  const [rejectReason, setRejectReason] = useState('')
  const [confirmAction, setConfirmAction] = useState<{
    type: 'submit' | 'approve' | 'cancel' | 'complete' | 'delete'
    so: SalesOrderItem
  } | null>(null)

  const ordersQuery = useInfiniteSearch({
    queryKey: ['sales', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listSalesOrdersApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const customersQuery = useQuery({
    queryKey: ['customers', 'active-options'],
    queryFn: () => listPartnersApi('customers', { status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canCreate && hasPermission(PERMISSIONS.CUSTOMER_READ),
  })

  const warehousesQuery = useQuery({
    queryKey: ['warehouses', 'active-options'],
    queryFn: () => listWarehousesApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canCreate && hasPermission(PERMISSIONS.WAREHOUSE_READ),
  })

  const productsQuery = useQuery({
    queryKey: ['products', 'active-options'],
    queryFn: () => listProductsApi({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canCreate && hasPermission(PERMISSIONS.PRODUCT_READ),
  })

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['sales'] })
    void queryClient.invalidateQueries({ queryKey: ['inventory'] })
  }

  const saveMutation = useMutation({
    mutationFn: async (values: SalesOrderFormValues) => {
      const payload = {
        customerId: values.customerId,
        warehouseId: values.warehouseId,
        orderDate: values.orderDate || undefined,
        requestedDeliveryDate: values.requestedDeliveryDate || undefined,
        notes: values.notes || undefined,
        items: values.items,
      }
      return editingSo
        ? updateSalesOrderApi(editingSo.id, payload)
        : createSalesOrderApi(payload)
    },
    onSuccess: () => {
      toast.success(editingSo ? 'Đã cập nhật SO' : 'Đã tạo SO nháp')
      setFormOpen(false)
      setEditingSo(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      so,
    }: {
      type: 'submit' | 'approve' | 'cancel' | 'complete' | 'delete'
      so: SalesOrderItem
    }) => {
      if (type === 'submit') return submitSalesOrderApi(so.id)
      if (type === 'approve') return approveSalesOrderApi(so.id)
      if (type === 'cancel') return cancelSalesOrderApi(so.id)
      if (type === 'complete') return completeSalesOrderApi(so.id)
      await deleteSalesOrderApi(so.id)
      return null
    },
    onSuccess: (_, vars) => {
      const msgs = {
        submit: 'Đã gửi duyệt SO (đã kiểm tra tồn kho khả dụng)',
        approve: 'Đã phê duyệt SO và giữ chỗ tồn kho',
        cancel: 'Đã hủy SO và giải phóng giữ chỗ tồn kho',
        complete: 'Đã hoàn tất đơn bán hàng',
        delete: 'Đã xóa SO nháp',
      }
      toast.success(msgs[vars.type])
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const rejectMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      rejectSalesOrderApi(id, reason),
    onSuccess: () => {
      toast.success('Đã từ chối SO')
      setRejectSo(null)
      setRejectReason('')
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<SalesOrderItem>[] = [
    {
      key: 'soNumber',
      header: 'Số SO & Khách hàng',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.soNumber}</p>
          <p className="text-xs text-muted-foreground">{row.customerName}</p>
        </div>
      ),
    },
    {
      key: 'warehouseName',
      header: 'Kho xuất',
      render: (row) => <span className="text-xs">{row.warehouseName}</span>,
    },
    {
      key: 'orderDate',
      header: 'Ngày đơn',
      render: (row) => <span className="text-xs tabular-nums">{row.orderDate}</span>,
    },
    {
      key: 'totalAmount',
      header: 'Tổng tiền',
      render: (row) => (
        <span className="font-semibold tabular-nums">{formatCurrency(row.totalAmount)}</span>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (row) => <StatusBadge status={row.status} />,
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
              aria-label={`Thao tác ${row.soNumber}`}
              className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
            >
              <MoreHorizontal className="size-4" />
            </DropdownMenuTrigger>
            <DropdownMenuContent>
              <DropdownMenuItem onClick={() => setDetailSo(row)}>
                <Eye className="size-4 text-muted-foreground" />
                Xem chi tiết
              </DropdownMenuItem>
              {row.status === 'DRAFT' && canCreate && (
                <DropdownMenuItem
                  onClick={() => {
                    setEditingSo(row)
                    setFormOpen(true)
                  }}
                >
                  <Pencil className="size-4 text-muted-foreground" />
                  Chỉnh sửa
                </DropdownMenuItem>
              )}
              {row.status === 'DRAFT' && canSubmit && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'submit', so: row })}>
                  <Send className="size-4 text-primary" />
                  Gửi phê duyệt
                </DropdownMenuItem>
              )}
              {row.status === 'PENDING' && canApprove && !isCreator && (
                <>
                  <DropdownMenuItem onClick={() => setConfirmAction({ type: 'approve', so: row })}>
                    <CheckCircle2 className="size-4 text-success" />
                    Duyệt & Giữ tồn kho
                  </DropdownMenuItem>
                  <DropdownMenuItem destructive onClick={() => setRejectSo(row)}>
                    <XCircle className="size-4" />
                    Từ chối SO
                  </DropdownMenuItem>
                </>
              )}
              {row.status === 'SHIPPED' && canApprove && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'complete', so: row })}>
                  <CheckCheck className="size-4 text-success" />
                  Hoàn tất đơn (COMPLETED)
                </DropdownMenuItem>
              )}
              {(row.status === 'DRAFT' || row.status === 'PENDING' || row.status === 'APPROVED') &&
                canCancel && (
                  <>
                    <DropdownMenuSeparator />
                    <DropdownMenuItem
                      destructive
                      onClick={() => setConfirmAction({ type: 'cancel', so: row })}
                    >
                      <XCircle className="size-4" />
                      Hủy đơn bán
                    </DropdownMenuItem>
                  </>
                )}
              {row.status === 'DRAFT' && canCreate && (
                <DropdownMenuItem
                  destructive
                  onClick={() => setConfirmAction({ type: 'delete', so: row })}
                >
                  <Trash2 className="size-4" />
                  Xóa bản nháp
                </DropdownMenuItem>
              )}
            </DropdownMenuContent>
          </DropdownMenu>
        )
      },
    },
  ]

  const errObj = ordersQuery.error ? normalizeApiError(ordersQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý đơn bán hàng (SO)"
        description="Kiểm tra tồn khả dụng, giữ chỗ nguyên tử khi duyệt (chống bán vượt tồn) và theo dõi giao hàng."
        actions={
          <PermissionGate permission={PERMISSIONS.SALES_CREATE}>
            <Button
              onClick={() => {
                setEditingSo(null)
                setFormOpen(true)
              }}
            >
              <Plus className="size-4" />
              Tạo đơn bán hàng
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={ordersQuery.items}
        getRowId={(r) => r.id}
        isLoading={ordersQuery.isLoading}
        isFetching={ordersQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void ordersQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm số SO..."
        filterSlot={
          <div className="w-44">
            <Select
              aria-label="Lọc trạng thái SO"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as SalesOrderStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PENDING">PENDING</option>
              <option value="APPROVED">APPROVED</option>
              <option value="PROCESSING">PROCESSING</option>
              <option value="SHIPPED">SHIPPED</option>
              <option value="COMPLETED">COMPLETED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="CANCELLED">CANCELLED</option>
            </Select>
          </div>
        }
        totalElements={ordersQuery.totalElements}
        hasNextPage={ordersQuery.hasNextPage}
        isFetchingNextPage={ordersQuery.isFetchingNextPage}
        onLoadMore={() => void ordersQuery.fetchNextPage()}
      />

      <SalesOrderFormDialog
        open={formOpen}
        so={editingSo}
        customers={customersQuery.data?.items ?? []}
        warehouses={warehousesQuery.data?.items ?? []}
        products={productsQuery.data?.items ?? []}
        loading={saveMutation.isPending}
        onOpenChange={(open) => {
          setFormOpen(open)
          if (!open) setEditingSo(null)
        }}
        onSubmit={async (values) => {
          await saveMutation.mutateAsync(values)
        }}
      />

      <SalesOrderDetailDialog
        so={detailSo}
        onOpenChange={(open) => !open && setDetailSo(null)}
      />

      <Dialog open={Boolean(rejectSo)} onOpenChange={(o) => !o && setRejectSo(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Từ chối đơn bán {rejectSo?.soNumber}</DialogTitle>
            <DialogDescription>Nhập lý do từ chối đơn bán hàng.</DialogDescription>
          </DialogHeader>
          <Textarea
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            placeholder="Lý do từ chối..."
          />
          <DialogFooter>
            <Button variant="outline" onClick={() => setRejectSo(null)}>
              Hủy
            </Button>
            <Button
              variant="destructive"
              disabled={rejectMutation.isPending}
              onClick={() => {
                if (rejectSo) rejectMutation.mutate({ id: rejectSo.id, reason: rejectReason })
              }}
            >
              {rejectMutation.isPending && <Loader2 className="size-4 animate-spin" />}
              Xác nhận từ chối
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(confirmAction)}
        onOpenChange={(open) => !open && setConfirmAction(null)}
        title={`Xác nhận ${confirmAction?.type?.toUpperCase() ?? ''} ${confirmAction?.so.soNumber ?? ''}?`}
        description="Hệ thống sẽ thực hiện kiểm tra tồn kho và cập nhật trạng thái đơn bán."
        confirmLabel="Xác nhận"
        destructive={confirmAction?.type === 'cancel' || confirmAction?.type === 'delete'}
        loading={workflowMutation.isPending}
        onConfirm={() => {
          if (confirmAction) workflowMutation.mutate(confirmAction)
        }}
      />
    </div>
  )
}
