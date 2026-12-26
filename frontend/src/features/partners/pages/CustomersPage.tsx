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
import { formatCurrency } from '@/design-system/tokens'
import type { RecordStatus } from '@/features/masterdata/api/masterdata.api'
import {
  createPartnerApi,
  deletePartnerApi,
  fetchCustomerSalesOrdersApi,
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

export function CustomersPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canUpdate = hasPermission(PERMISSIONS.CUSTOMER_UPDATE)
  const canDelete = hasPermission(PERMISSIONS.CUSTOMER_DELETE)
  const canViewSo = hasPermission(PERMISSIONS.SALES_READ)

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
  const [historyCustomer, setHistoryCustomer] = useState<PartnerItem | null>(null)

  const customersQuery = useInfiniteSearch({
    queryKey: ['customers', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listPartnersApi(
        'customers',
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const soHistoryQuery = useQuery({
    queryKey: ['customers', historyCustomer?.id, 'sales-orders'],
    queryFn: () => fetchCustomerSalesOrdersApi(historyCustomer!.id),
    enabled: Boolean(historyCustomer) && canViewSo,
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
        return updatePartnerApi('customers', editing.id, clean)
      }
      return createPartnerApi('customers', { code: values.code.toUpperCase(), ...clean })
    },
    onSuccess: () => {
      toast.success(editing ? 'Đã cập nhật khách hàng' : 'Đã thêm khách hàng mới')
      setFormOpen(false)
      setEditing(null)
      void queryClient.invalidateQueries({ queryKey: ['customers'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: RecordStatus }) =>
      updatePartnerStatusApi('customers', id, status),
    onSuccess: () => {
      toast.success('Đã cập nhật trạng thái khách hàng')
      setStatusTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['customers'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => deletePartnerApi('customers', id),
    onSuccess: () => {
      toast.success('Đã xóa khách hàng')
      setDeleteTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['customers'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<PartnerItem>[] = [
    {
      key: 'code',
      header: 'Khách hàng',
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
            {canViewSo && (
              <DropdownMenuItem onClick={() => setHistoryCustomer(row)}>
                <History className="size-4 text-muted-foreground" />
                Lịch sử đơn bán hàng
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
                {row.status === 'ACTIVE' ? 'Ngừng hoạt động' : 'Kích hoạt'}
              </DropdownMenuItem>
            )}
            {canDelete && (
              <>
                <DropdownMenuSeparator />
                <DropdownMenuItem destructive onClick={() => setDeleteTarget(row)}>
                  <Trash2 className="size-4" />
                  Xóa khách hàng
                </DropdownMenuItem>
              </>
            )}
          </DropdownMenuContent>
        </DropdownMenu>
      ),
    },
  ]

  const errObj = customersQuery.error ? normalizeApiError(customersQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý khách hàng"
        description="Khách hàng nghiệp vụ (không phải tài khoản đăng nhập hệ thống) và lịch sử đơn bán hàng."
        actions={
          <PermissionGate permission={PERMISSIONS.CUSTOMER_CREATE}>
            <Button
              onClick={() => {
                setEditing(null)
                setFormOpen(true)
              }}
            >
              <Plus className="size-4" />
              Thêm khách hàng
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={customersQuery.items}
        getRowId={(r) => r.id}
        isLoading={customersQuery.isLoading}
        isFetching={customersQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void customersQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm mã, tên, email khách hàng..."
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
        totalElements={customersQuery.totalElements}
        hasNextPage={customersQuery.hasNextPage}
        isFetchingNextPage={customersQuery.isFetchingNextPage}
        onLoadMore={() => void customersQuery.fetchNextPage()}
      />

      <PartnerFormDialog
        open={formOpen}
        entityLabel="khách hàng"
        codeExample="CUST-001"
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

      <Dialog open={Boolean(historyCustomer)} onOpenChange={(o) => !o && setHistoryCustomer(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>Đơn bán hàng: {historyCustomer?.name}</DialogTitle>
            <DialogDescription>
              Lịch sử đơn bán gắn với khách hàng {historyCustomer?.code}.
            </DialogDescription>
          </DialogHeader>
          <div className="max-h-96 space-y-2 overflow-y-auto pr-1 text-xs">
            {soHistoryQuery.isLoading ? (
              <Skeleton className="h-12 w-full" />
            ) : (soHistoryQuery.data?.items.length ?? 0) === 0 ? (
              <p className="py-6 text-center text-muted-foreground">
                Khách hàng chưa có đơn bán hàng nào.
              </p>
            ) : (
              soHistoryQuery.data?.items.map((so) => (
                <div
                  key={so.id}
                  className="flex items-center justify-between rounded-lg border px-3 py-2"
                >
                  <div>
                    <span className="font-mono font-semibold">{so.soNumber}</span>
                    <span className="ml-2 text-muted-foreground">{so.warehouseName}</span>
                    <p className="text-[11px] text-muted-foreground">{so.orderDate}</p>
                  </div>
                  <div className="flex items-center gap-2 tabular-nums">
                    <span className="font-medium">{formatCurrency(so.totalAmount)}</span>
                    <StatusBadge status={so.status} />
                  </div>
                </div>
              ))
            )}
          </div>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(statusTarget)}
        onOpenChange={(open) => !open && setStatusTarget(null)}
        title={`Đổi trạng thái ${statusTarget?.item.code}?`}
        description={`Khách hàng sẽ chuyển sang trạng thái ${statusTarget?.nextStatus}.`}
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
        title={`Xóa khách hàng ${deleteTarget?.code}?`}
        description="Khách hàng đã có đơn bán hàng sẽ không thể xóa."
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
