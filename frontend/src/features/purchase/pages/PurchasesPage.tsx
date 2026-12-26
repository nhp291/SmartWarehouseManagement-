import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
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
  approvePurchaseOrderApi,
  cancelPurchaseOrderApi,
  createPurchaseOrderApi,
  deletePurchaseOrderApi,
  listPurchaseOrdersApi,
  rejectPurchaseOrderApi,
  submitPurchaseOrderApi,
  updatePurchaseOrderApi,
  type PurchaseOrderItem,
  type PurchaseOrderStatus,
} from '@/features/purchase/api/purchase.api'
import {
  PurchaseOrderDetailDialog,
  PurchaseOrderFormDialog,
  type PurchaseOrderFormValues,
} from '@/features/purchase/components/PurchaseOrderDialogs'
import { listWarehousesApi } from '@/features/warehouses/api/warehouses.api'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function PurchasesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const currentUsername = useAuthStore((s) => s.user?.username)

  const canCreate = hasPermission(PERMISSIONS.PURCHASE_CREATE)
  const canSubmit = hasPermission(PERMISSIONS.PURCHASE_SUBMIT)
  const canApprove = hasPermission(PERMISSIONS.PURCHASE_APPROVE)
  const canCancel = hasPermission(PERMISSIONS.PURCHASE_CANCEL)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<PurchaseOrderStatus | ''>('')

  const [formOpen, setFormOpen] = useState(false)
  const [editingPo, setEditingPo] = useState<PurchaseOrderItem | null>(null)
  const [detailPo, setDetailPo] = useState<PurchaseOrderItem | null>(null)
  const [rejectPo, setRejectPo] = useState<PurchaseOrderItem | null>(null)
  const [rejectReason, setRejectReason] = useState('')
  const [confirmAction, setConfirmAction] = useState<{
    type: 'submit' | 'approve' | 'cancel' | 'delete'
    po: PurchaseOrderItem
  } | null>(null)

  const ordersQuery = useInfiniteSearch({
    queryKey: ['purchases', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listPurchaseOrdersApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const suppliersQuery = useQuery({
    queryKey: ['suppliers', 'active-options'],
    queryFn: () => listPartnersApi('suppliers', { status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canCreate && hasPermission(PERMISSIONS.SUPPLIER_READ),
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

  const invalidate = () => void queryClient.invalidateQueries({ queryKey: ['purchases'] })

  const saveMutation = useMutation({
    mutationFn: async (values: PurchaseOrderFormValues) => {
      const payload = {
        supplierId: values.supplierId,
        warehouseId: values.warehouseId,
        orderDate: values.orderDate || undefined,
        expectedDate: values.expectedDate || undefined,
        notes: values.notes || undefined,
        items: values.items,
      }
      return editingPo
        ? updatePurchaseOrderApi(editingPo.id, payload)
        : createPurchaseOrderApi(payload)
    },
    onSuccess: () => {
      toast.success(editingPo ? 'Đã cập nhật PO' : 'Đã tạo PO nháp')
      setFormOpen(false)
      setEditingPo(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const workflowMutation = useMutation({
    mutationFn: async ({
      type,
      po,
    }: {
      type: 'submit' | 'approve' | 'cancel' | 'delete'
      po: PurchaseOrderItem
    }) => {
      if (type === 'submit') return submitPurchaseOrderApi(po.id)
      if (type === 'approve') return approvePurchaseOrderApi(po.id)
      if (type === 'cancel') return cancelPurchaseOrderApi(po.id)
      await deletePurchaseOrderApi(po.id)
      return null
    },
    onSuccess: (_, vars) => {
      const msgMap = {
        submit: 'Đã gửi duyệt PO',
        approve: 'Đã phê duyệt PO',
        cancel: 'Đã hủy PO',
        delete: 'Đã xóa PO nháp',
      }
      toast.success(msgMap[vars.type])
      setConfirmAction(null)
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const rejectMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      rejectPurchaseOrderApi(id, reason),
    onSuccess: () => {
      toast.success('Đã từ chối PO')
      setRejectPo(null)
      setRejectReason('')
      invalidate()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<PurchaseOrderItem>[] = [
    {
      key: 'poNumber',
      header: 'Số PO & NCC',
      render: (row) => (
        <div>
          <p className="font-mono text-xs font-semibold text-foreground">{row.poNumber}</p>
          <p className="text-xs text-muted-foreground">{row.supplierName}</p>
        </div>
      ),
    },
    {
      key: 'warehouseName',
      header: 'Kho nhận',
      render: (row) => <span className="text-xs">{row.warehouseName}</span>,
    },
    {
      key: 'orderDate',
      header: 'Ngày đặt',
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
              aria-label={`Thao tác ${row.poNumber}`}
              className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
            >
              <MoreHorizontal className="size-4" />
            </DropdownMenuTrigger>
            <DropdownMenuContent>
              <DropdownMenuItem onClick={() => setDetailPo(row)}>
                <Eye className="size-4 text-muted-foreground" />
                Xem chi tiết & Lịch sử
              </DropdownMenuItem>
              {row.status === 'DRAFT' && canCreate && (
                <DropdownMenuItem
                  onClick={() => {
                    setEditingPo(row)
                    setFormOpen(true)
                  }}
                >
                  <Pencil className="size-4 text-muted-foreground" />
                  Chỉnh sửa
                </DropdownMenuItem>
              )}
              {row.status === 'DRAFT' && canSubmit && (
                <DropdownMenuItem onClick={() => setConfirmAction({ type: 'submit', po: row })}>
                  <Send className="size-4 text-primary" />
                  Gửi phê duyệt
                </DropdownMenuItem>
              )}
              {row.status === 'PENDING' && canApprove && !isCreator && (
                <>
                  <DropdownMenuItem onClick={() => setConfirmAction({ type: 'approve', po: row })}>
                    <CheckCircle2 className="size-4 text-success" />
                    Phê duyệt PO
                  </DropdownMenuItem>
                  <DropdownMenuItem destructive onClick={() => setRejectPo(row)}>
                    <XCircle className="size-4" />
                    Từ chối PO
                  </DropdownMenuItem>
                </>
              )}
              {(row.status === 'DRAFT' || row.status === 'PENDING' || row.status === 'APPROVED') &&
                canCancel && (
                  <>
                    <DropdownMenuSeparator />
                    <DropdownMenuItem
                      destructive
                      onClick={() => setConfirmAction({ type: 'cancel', po: row })}
                    >
                      <XCircle className="size-4" />
                      Hủy đơn mua
                    </DropdownMenuItem>
                  </>
                )}
              {row.status === 'DRAFT' && canCreate && (
                <DropdownMenuItem
                  destructive
                  onClick={() => setConfirmAction({ type: 'delete', po: row })}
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
        title="Quản lý đơn mua hàng (PO)"
        description="Lập đơn mua, gửi duyệt maker-checker (người tạo không thể tự duyệt) và theo dõi tiến độ nhập kho."
        actions={
          <PermissionGate permission={PERMISSIONS.PURCHASE_CREATE}>
            <Button
              onClick={() => {
                setEditingPo(null)
                setFormOpen(true)
              }}
            >
              <Plus className="size-4" />
              Tạo đơn mua hàng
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
        searchPlaceholder="Tìm số PO..."
        filterSlot={
          <div className="w-48">
            <Select
              aria-label="Lọc trạng thái PO"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as PurchaseOrderStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PENDING">PENDING</option>
              <option value="APPROVED">APPROVED</option>
              <option value="PARTIALLY_RECEIVED">PARTIALLY_RECEIVED</option>
              <option value="RECEIVED">RECEIVED</option>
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

      <PurchaseOrderFormDialog
        open={formOpen}
        po={editingPo}
        suppliers={suppliersQuery.data?.items ?? []}
        warehouses={warehousesQuery.data?.items ?? []}
        products={productsQuery.data?.items ?? []}
        loading={saveMutation.isPending}
        onOpenChange={(open) => {
          setFormOpen(open)
          if (!open) setEditingPo(null)
        }}
        onSubmit={async (values) => {
          await saveMutation.mutateAsync(values)
        }}
      />

      <PurchaseOrderDetailDialog
        po={detailPo}
        onOpenChange={(open) => !open && setDetailPo(null)}
      />

      <Dialog open={Boolean(rejectPo)} onOpenChange={(o) => !o && setRejectPo(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Từ chối đơn mua {rejectPo?.poNumber}</DialogTitle>
            <DialogDescription>Nhập lý do từ chối để nhân viên mua hàng điều chỉnh.</DialogDescription>
          </DialogHeader>
          <Textarea
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            placeholder="Lý do từ chối..."
          />
          <DialogFooter>
            <Button variant="outline" onClick={() => setRejectPo(null)}>
              Hủy
            </Button>
            <Button
              variant="destructive"
              disabled={rejectMutation.isPending}
              onClick={() => {
                if (rejectPo) {
                  rejectMutation.mutate({ id: rejectPo.id, reason: rejectReason })
                }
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
        title={`Xác nhận ${confirmAction?.type?.toUpperCase() ?? ''} ${confirmAction?.po.poNumber ?? ''}?`}
        description="Hành động sẽ cập nhật trạng thái đơn mua trên Backend và ghi nhận Audit Log."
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
