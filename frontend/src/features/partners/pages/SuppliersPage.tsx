import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { History, MoreHorizontal, Pencil, Plus, Power, Trash2 } from 'lucide-react'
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
import { Skeleton } from '@/components/ui/skeleton'
import { formatCurrency, formatDateTime } from '@/design-system/tokens'
import type { RecordStatus } from '@/features/masterdata/api/masterdata.api'
import {
  createPartnerApi,
  deletePartnerApi,
  fetchSupplierGoodsReceiptsApi,
  fetchSupplierPurchaseOrdersApi,
  listPartnersApi,
  updatePartnerApi,
  updatePartnerStatusApi,
  type PartnerItem,
} from '@/features/partners/api/partners.api'
import {
  PartnerFormDialog,
  type PartnerFormValues,
} from '@/features/partners/components/PartnerFormDialog'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function SuppliersPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canUpdate = hasPermission(PERMISSIONS.SUPPLIER_UPDATE)
  const canDelete = hasPermission(PERMISSIONS.SUPPLIER_DELETE)
  const canViewPo = hasPermission(PERMISSIONS.PURCHASE_READ)
  const canViewGr = hasPermission(PERMISSIONS.RECEIPT_READ)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<RecordStatus | ''>('')

  const [formOpen, setFormOpen] = useState(false)
  const [editing, setEditing] = useState<PartnerItem | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<PartnerItem | null>(null)
  const [statusTarget, setStatusTarget] = useState<{
    item: PartnerItem
    nextStatus: RecordStatus
  } | null>(null)
  const [historySupplier, setHistorySupplier] = useState<PartnerItem | null>(null)

  const suppliersQuery = useInfiniteSearch({
    queryKey: ['suppliers', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listPartnersApi(
        'suppliers',
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const poHistoryQuery = useQuery({
    queryKey: ['suppliers', historySupplier?.id, 'purchase-orders'],
    queryFn: () => fetchSupplierPurchaseOrdersApi(historySupplier!.id),
    enabled: Boolean(historySupplier) && canViewPo,
  })

  const grHistoryQuery = useQuery({
    queryKey: ['suppliers', historySupplier?.id, 'goods-receipts'],
    queryFn: () => fetchSupplierGoodsReceiptsApi(historySupplier!.id),
    enabled: Boolean(historySupplier) && canViewGr,
  })

  const saveMutation = useMutation({
    mutationFn: async (values: PartnerFormValues) => {
      const clean = {
        name: values.name,
        contactName: values.contactName || undefined,
        phone: values.phone || undefined,
        email: values.email || undefined,
        address: values.address || undefined,
      }
      if (editing) {
        return updatePartnerApi('suppliers', editing.id, clean)
      }
      return createPartnerApi('suppliers', { code: values.code.toUpperCase(), ...clean })
    },
    onSuccess: () => {
      toast.success(editing ? 'Đã cập nhật nhà cung cấp' : 'Đã thêm nhà cung cấp mới')
      setFormOpen(false)
      setEditing(null)
      void queryClient.invalidateQueries({ queryKey: ['suppliers'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: RecordStatus }) =>
      updatePartnerStatusApi('suppliers', id, status),
    onSuccess: () => {
      toast.success('Đã cập nhật trạng thái hợp tác')
      setStatusTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['suppliers'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => deletePartnerApi('suppliers', id),
    onSuccess: () => {
      toast.success('Đã xóa nhà cung cấp')
      setDeleteTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['suppliers'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<PartnerItem>[] = [
    {
      key: 'code',
      header: 'Nhà cung cấp',
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.name}</p>
          <p className="font-mono text-xs text-muted-foreground">{row.code}</p>
        </div>
      ),
    },
    {
      key: 'contactName',
      header: 'Liên hệ',
      render: (row) => (
        <div className="text-xs">
          <p className="text-foreground">{row.contactName ?? '—'}</p>
          <p className="text-muted-foreground">
            {row.phone ?? '—'} {row.email ? `· ${row.email}` : ''}
          </p>
        </div>
      ),
    },
    {
      key: 'address',
      header: 'Địa chỉ',
      render: (row) => (
        <p className="max-w-xs truncate text-xs text-muted-foreground">{row.address ?? '—'}</p>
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
      render: (row) => (
        <DropdownMenu>
          <DropdownMenuTrigger
            aria-label={`Thao tác ${row.code}`}
            className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
          >
            <MoreHorizontal className="size-4" />
          </DropdownMenuTrigger>
          <DropdownMenuContent>
            {(canViewPo || canViewGr) && (
              <DropdownMenuItem onClick={() => setHistorySupplier(row)}>
                <History className="size-4 text-muted-foreground" />
                Lịch sử mua & nhập hàng
              </DropdownMenuItem>
            )}
            {canUpdate && (
              <DropdownMenuItem
                onClick={() => {
                  setEditing(row)
                  setFormOpen(true)
                }}
              >
                <Pencil className="size-4 text-muted-foreground" />
                Chỉnh sửa
              </DropdownMenuItem>
            )}
            {canUpdate && (
              <DropdownMenuItem
                onClick={() =>
                  setStatusTarget({
                    item: row,
                    nextStatus: row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
                  })
                }
              >
                <Power className="size-4 text-muted-foreground" />
                {row.status === 'ACTIVE' ? 'Ngừng hợp tác' : 'Kích hoạt hợp tác'}
              </DropdownMenuItem>
            )}
            {canDelete && (
              <>
                <DropdownMenuSeparator />
                <DropdownMenuItem destructive onClick={() => setDeleteTarget(row)}>
                  <Trash2 className="size-4" />
                  Xóa nhà cung cấp
                </DropdownMenuItem>
              </>
            )}
          </DropdownMenuContent>
        </DropdownMenu>
      ),
    },
  ]

  const errObj = suppliersQuery.error ? normalizeApiError(suppliersQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý nhà cung cấp"
        description="Thông tin đối tác cung ứng, trạng thái hợp tác và lịch sử đơn mua / phiếu nhập."
        actions={
          <PermissionGate permission={PERMISSIONS.SUPPLIER_CREATE}>
            <Button
              onClick={() => {
                setEditing(null)
                setFormOpen(true)
              }}
            >
              <Plus className="size-4" />
              Thêm nhà cung cấp
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={suppliersQuery.items}
        getRowId={(r) => r.id}
        isLoading={suppliersQuery.isLoading}
        isFetching={suppliersQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void suppliersQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm mã, tên, email nhà cung cấp..."
        filterSlot={
          <div className="w-40">
            <Select
              aria-label="Lọc trạng thái"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as RecordStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="INACTIVE">INACTIVE</option>
            </Select>
          </div>
        }
        totalElements={suppliersQuery.totalElements}
        hasNextPage={suppliersQuery.hasNextPage}
        isFetchingNextPage={suppliersQuery.isFetchingNextPage}
        onLoadMore={() => void suppliersQuery.fetchNextPage()}
      />

      <PartnerFormDialog
        open={formOpen}
        entityLabel="nhà cung cấp"
        codeExample="SUP-001"
        partner={editing}
        loading={saveMutation.isPending}
        onOpenChange={(open) => {
          setFormOpen(open)
          if (!open) setEditing(null)
        }}
        onSubmit={async (values) => {
          await saveMutation.mutateAsync(values)
        }}
      />

      <Dialog open={Boolean(historySupplier)} onOpenChange={(o) => !o && setHistorySupplier(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Lịch sử giao dịch: {historySupplier?.name}</DialogTitle>
            <DialogDescription>
              Đơn mua hàng (PO) và phiếu nhập kho (GR) gắn với nhà cung cấp {historySupplier?.code}.
            </DialogDescription>
          </DialogHeader>
          <div className="max-h-96 space-y-4 overflow-y-auto pr-1 text-xs">
            {canViewPo && (
              <div className="space-y-2">
                <h4 className="font-semibold text-foreground uppercase">Đơn mua hàng gần nhất</h4>
                {poHistoryQuery.isLoading ? (
                  <Skeleton className="h-12 w-full" />
                ) : (poHistoryQuery.data?.items.length ?? 0) === 0 ? (
                  <p className="text-muted-foreground">Chưa có đơn mua hàng nào.</p>
                ) : (
                  poHistoryQuery.data?.items.map((po) => (
                    <div
                      key={po.id}
                      className="flex items-center justify-between rounded-lg border px-3 py-2"
                    >
                      <div>
                        <span className="font-mono font-semibold">{po.poNumber}</span>
                        <span className="ml-2 text-muted-foreground">{po.warehouseName}</span>
                      </div>
                      <div className="flex items-center gap-2 tabular-nums">
                        <span className="font-medium">{formatCurrency(po.totalAmount)}</span>
                        <StatusBadge status={po.status} />
                      </div>
                    </div>
                  ))
                )}
              </div>
            )}

            {canViewGr && (
              <div className="space-y-2">
                <h4 className="font-semibold text-foreground uppercase">Phiếu nhập kho gần nhất</h4>
                {grHistoryQuery.isLoading ? (
                  <Skeleton className="h-12 w-full" />
                ) : (grHistoryQuery.data?.items.length ?? 0) === 0 ? (
                  <p className="text-muted-foreground">Chưa có phiếu nhập kho nào.</p>
                ) : (
                  grHistoryQuery.data?.items.map((gr) => (
                    <div
                      key={gr.id}
                      className="flex items-center justify-between rounded-lg border px-3 py-2"
                    >
                      <div>
                        <span className="font-mono font-semibold">{gr.receiptNumber}</span>
                        <span className="ml-2 text-muted-foreground">
                          {gr.poNumber ? `PO ${gr.poNumber}` : gr.warehouseName}
                        </span>
                      </div>
                      <div className="flex items-center gap-2 tabular-nums">
                        <span className="text-muted-foreground">{formatDateTime(gr.createdAt)}</span>
                        <StatusBadge status={gr.status} />
                      </div>
                    </div>
                  ))
                )}
              </div>
            )}
          </div>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(statusTarget)}
        onOpenChange={(open) => !open && setStatusTarget(null)}
        title={`Đổi trạng thái ${statusTarget?.item.code}?`}
        description={`Nhà cung cấp sẽ chuyển sang trạng thái ${statusTarget?.nextStatus}.`}
        confirmLabel="Xác nhận"
        destructive={statusTarget?.nextStatus === 'INACTIVE'}
        loading={statusMutation.isPending}
        onConfirm={() => {
          if (statusTarget) {
            statusMutation.mutate({ id: statusTarget.item.id, status: statusTarget.nextStatus })
          }
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title={`Xóa nhà cung cấp ${deleteTarget?.code}?`}
        description="Nhà cung cấp đã phát sinh đơn mua sẽ bị chặn xóa; hãy chuyển sang INACTIVE."
        confirmLabel="Xóa"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.id)
        }}
      />
    </div>
  )
}
