import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { MapPin, MoreHorizontal, Pencil, Plus, Power, Trash2, Users } from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Select } from '@/components/ui/select'
import { formatDateTime } from '@/design-system/tokens'
import {
  createWarehouseApi,
  deleteWarehouseApi,
  listWarehousesApi,
  updateWarehouseApi,
  updateWarehouseStatusApi,
  type WarehouseItem,
  type WarehouseStatus,
} from '@/features/warehouses/api/warehouses.api'
import {
  WarehouseFormDialog,
  WarehouseLocationsDialog,
  WarehouseScopeDialog,
  type WarehouseFormValues,
} from '@/features/warehouses/components/WarehouseDialogs'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { useInfiniteSearch } from '@/hooks/useInfiniteSearch'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function WarehousesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canManage = hasPermission(PERMISSIONS.WAREHOUSE_MANAGE)
  const canAssignScope = hasPermission(PERMISSIONS.WAREHOUSE_SCOPE_ASSIGN)

  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebouncedValue(keyword, 250)
  const [statusFilter, setStatusFilter] = useState<WarehouseStatus | ''>('')

  const [formOpen, setFormOpen] = useState(false)
  const [editing, setEditing] = useState<WarehouseItem | null>(null)
  const [locationsWh, setLocationsWh] = useState<WarehouseItem | null>(null)
  const [scopeWh, setScopeWh] = useState<WarehouseItem | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<WarehouseItem | null>(null)
  const [statusTarget, setStatusTarget] = useState<{
    wh: WarehouseItem
    nextStatus: WarehouseStatus
  } | null>(null)

  const warehousesQuery = useInfiniteSearch({
    queryKey: ['warehouses', { keyword: debouncedKeyword.trim(), statusFilter }],
    queryFn: ({ page, size, signal }) =>
      listWarehousesApi(
        {
          keyword: debouncedKeyword.trim() || undefined,
          status: statusFilter,
          page,
          size,
        },
        signal,
      ),
  })

  const saveMutation = useMutation({
    mutationFn: async (values: WarehouseFormValues) => {
      if (editing) {
        return updateWarehouseApi(editing.id, {
          name: values.name,
          address: values.address || undefined,
        })
      }
      return createWarehouseApi({
        code: values.code.toUpperCase(),
        name: values.name,
        address: values.address || undefined,
      })
    },
    onSuccess: () => {
      toast.success(editing ? 'Đã cập nhật kho' : 'Đã tạo kho mới')
      setFormOpen(false)
      setEditing(null)
      void queryClient.invalidateQueries({ queryKey: ['warehouses'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: WarehouseStatus }) =>
      updateWarehouseStatusApi(id, status),
    onSuccess: () => {
      toast.success('Đã cập nhật trạng thái kho')
      setStatusTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['warehouses'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteMutation = useMutation({
    mutationFn: deleteWarehouseApi,
    onSuccess: () => {
      toast.success('Đã xóa kho hàng')
      setDeleteTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['warehouses'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<WarehouseItem>[] = [
    {
      key: 'code',
      header: 'Kho hàng',
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.name}</p>
          <p className="font-mono text-xs text-muted-foreground">{row.code}</p>
        </div>
      ),
    },
    {
      key: 'address',
      header: 'Địa chỉ',
      render: (row) => (
        <p className="max-w-sm truncate text-xs text-muted-foreground">{row.address ?? '—'}</p>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: 'updatedAt',
      header: 'Cập nhật',
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">
          {formatDateTime(row.updatedAt)}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1.5">
          <Button variant="outline" size="xs" onClick={() => setLocationsWh(row)}>
            <MapPin className="size-3.5" />
            Vị trí
          </Button>
          {canAssignScope && (
            <Button variant="outline" size="xs" onClick={() => setScopeWh(row)}>
              <Users className="size-3.5" />
              Nhân sự
            </Button>
          )}
          {canManage && (
            <DropdownMenu>
              <DropdownMenuTrigger
                aria-label={`Thao tác ${row.code}`}
                className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
              >
                <MoreHorizontal className="size-4" />
              </DropdownMenuTrigger>
              <DropdownMenuContent>
                <DropdownMenuItem
                  onClick={() => {
                    setEditing(row)
                    setFormOpen(true)
                  }}
                >
                  <Pencil className="size-4 text-muted-foreground" />
                  Chỉnh sửa
                </DropdownMenuItem>
                <DropdownMenuItem
                  onClick={() =>
                    setStatusTarget({
                      wh: row,
                      nextStatus: row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
                    })
                  }
                >
                  <Power className="size-4 text-muted-foreground" />
                  {row.status === 'ACTIVE' ? 'Ngừng hoạt động' : 'Kích hoạt'}
                </DropdownMenuItem>
                <DropdownMenuSeparator />
                <DropdownMenuItem destructive onClick={() => setDeleteTarget(row)}>
                  <Trash2 className="size-4" />
                  Xóa kho
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          )}
        </div>
      ),
    },
  ]

  const errObj = warehousesQuery.error ? normalizeApiError(warehousesQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý kho hàng"
        description="Quản lý danh sách kho, vị trí lưu trữ (Zone/Aisle/Rack/Bin) và phân quyền truy cập theo kho."
        actions={
          <PermissionGate permission={PERMISSIONS.WAREHOUSE_MANAGE}>
            <Button
              onClick={() => {
                setEditing(null)
                setFormOpen(true)
              }}
            >
              <Plus className="size-4" />
              Thêm kho hàng
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={warehousesQuery.items}
        getRowId={(r) => r.id}
        isLoading={warehousesQuery.isLoading}
        isFetching={warehousesQuery.isFetching}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void warehousesQuery.refetch()}
        searchValue={keyword}
        onSearchChange={setKeyword}
        searchPlaceholder="Tìm mã hoặc tên kho..."
        filterSlot={
          <div className="w-40">
            <Select
              aria-label="Lọc trạng thái"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as WarehouseStatus | '')}
            >
              <option value="">Tất cả trạng thái</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="INACTIVE">INACTIVE</option>
            </Select>
          </div>
        }
        totalElements={warehousesQuery.totalElements}
        hasNextPage={warehousesQuery.hasNextPage}
        isFetchingNextPage={warehousesQuery.isFetchingNextPage}
        onLoadMore={() => void warehousesQuery.fetchNextPage()}
      />

      <WarehouseFormDialog
        open={formOpen}
        warehouse={editing}
        loading={saveMutation.isPending}
        onOpenChange={(open) => {
          setFormOpen(open)
          if (!open) setEditing(null)
        }}
        onSubmit={async (values) => {
          await saveMutation.mutateAsync(values)
        }}
      />

      <WarehouseLocationsDialog
        warehouse={locationsWh}
        canManage={canManage}
        onOpenChange={(open) => !open && setLocationsWh(null)}
      />

      <WarehouseScopeDialog
        warehouse={scopeWh}
        onOpenChange={(open) => !open && setScopeWh(null)}
      />

      <ConfirmDialog
        open={Boolean(statusTarget)}
        onOpenChange={(open) => !open && setStatusTarget(null)}
        title={`Đổi trạng thái kho ${statusTarget?.wh.code}?`}
        description={`Kho sẽ chuyển sang trạng thái ${statusTarget?.nextStatus}.`}
        confirmLabel="Xác nhận"
        destructive={statusTarget?.nextStatus === 'INACTIVE'}
        loading={statusMutation.isPending}
        onConfirm={() => {
          if (statusTarget) {
            statusMutation.mutate({ id: statusTarget.wh.id, status: statusTarget.nextStatus })
          }
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title={`Xóa kho ${deleteTarget?.code}?`}
        description="Kho đang có vị trí lưu trữ, tồn kho hoặc giao dịch mở sẽ không thể xóa."
        confirmLabel="Xóa kho"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.id)
        }}
      />
    </div>
  )
}
