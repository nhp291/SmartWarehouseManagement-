import { useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Key, Lock, Pencil, Plus, ShieldCheck, Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  assignRolePermissionsApi,
  createRoleApi,
  deleteRoleApi,
  listPermissionsGroupedApi,
  listRolesApi,
  updateRoleApi,
  type RoleItem,
} from '@/features/roles/api/roles.api'
import { CreateRoleDialog, EditRoleDialog } from '@/features/roles/components/RoleFormDialog'
import { RolePermissionsDialog } from '@/features/roles/components/RolePermissionsDialog'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function RolesPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canManage = hasPermission(PERMISSIONS.ROLE_MANAGE)
  const canReadPermissions = hasPermission(PERMISSIONS.PERMISSION_READ)

  const [search, setSearch] = useState('')
  const [createOpen, setCreateOpen] = useState(false)
  const [editRole, setEditRole] = useState<RoleItem | null>(null)
  const [permRole, setPermRole] = useState<RoleItem | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<RoleItem | null>(null)

  const rolesQuery = useQuery({
    queryKey: ['roles'],
    queryFn: listRolesApi,
  })

  const permissionsQuery = useQuery({
    queryKey: ['permissions', 'grouped'],
    queryFn: listPermissionsGroupedApi,
    enabled: canReadPermissions,
  })

  const createMutation = useMutation({
    mutationFn: createRoleApi,
    onSuccess: () => {
      toast.success('Đã tạo vai trò mới')
      setCreateOpen(false)
      void queryClient.invalidateQueries({ queryKey: ['roles'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, values }: { id: number; values: { name: string; description?: string } }) =>
      updateRoleApi(id, values),
    onSuccess: () => {
      toast.success('Đã cập nhật vai trò')
      setEditRole(null)
      void queryClient.invalidateQueries({ queryKey: ['roles'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteMutation = useMutation({
    mutationFn: deleteRoleApi,
    onSuccess: () => {
      toast.success('Đã xóa vai trò tùy chỉnh')
      setDeleteTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['roles'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const assignPermMutation = useMutation({
    mutationFn: ({ id, permissionCodes }: { id: number; permissionCodes: string[] }) =>
      assignRolePermissionsApi(id, permissionCodes),
    onSuccess: () => {
      toast.success('Đã cập nhật ma trận quyền cho vai trò')
      setPermRole(null)
      void queryClient.invalidateQueries({ queryKey: ['roles'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const filteredRoles = useMemo(() => {
    const items = rolesQuery.data ?? []
    const q = search.trim().toLowerCase()
    if (!q) return items
    return items.filter(
      (r) =>
        r.code.toLowerCase().includes(q) ||
        r.name.toLowerCase().includes(q) ||
        (r.description ?? '').toLowerCase().includes(q),
    )
  }, [rolesQuery.data, search])

  const columns: readonly DataTableColumn<RoleItem>[] = [
    {
      key: 'code',
      header: 'Vai trò',
      render: (row) => (
        <div className="space-y-0.5">
          <div className="flex items-center gap-2">
            <span className="font-mono text-xs font-semibold text-foreground">
              {row.code}
            </span>
            {row.system ? (
              <StatusBadge status="SYSTEM" tone="info" label="Hệ thống" />
            ) : (
              <StatusBadge status="CUSTOM" tone="neutral" label="Tùy chỉnh" />
            )}
          </div>
          <p className="text-xs font-medium text-muted-foreground">{row.name}</p>
        </div>
      ),
    },
    {
      key: 'description',
      header: 'Mô tả',
      render: (row) => (
        <p className="max-w-xs truncate text-xs text-muted-foreground">
          {row.description ?? '—'}
        </p>
      ),
    },
    {
      key: 'permissions',
      header: 'Quyền RBAC',
      render: (row) => (
        <div className="flex items-center gap-1.5">
          <Badge variant="secondary" className="tabular-nums">
            <ShieldCheck className="mr-1 size-3" />
            {row.permissions.length} quyền
          </Badge>
        </div>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1.5">
          {canManage && canReadPermissions && (
            <Button variant="outline" size="xs" onClick={() => setPermRole(row)}>
              <Key className="size-3.5" />
              Phân quyền
            </Button>
          )}
          {canManage && (
            <Button
              variant="ghost"
              size="icon-xs"
              aria-label={`Sửa ${row.code}`}
              onClick={() => setEditRole(row)}
            >
              <Pencil className="size-3.5" />
            </Button>
          )}
          {canManage &&
            (row.system ? (
              <Button
                variant="ghost"
                size="icon-xs"
                disabled
                title="Vai trò hệ thống không được phép xóa"
              >
                <Lock className="size-3.5 text-muted-foreground" />
              </Button>
            ) : (
              <Button
                variant="ghost"
                size="icon-xs"
                aria-label={`Xóa ${row.code}`}
                onClick={() => setDeleteTarget(row)}
              >
                <Trash2 className="size-3.5 text-destructive" />
              </Button>
            ))}
        </div>
      ),
    },
  ]

  const errObj = rolesQuery.error ? normalizeApiError(rolesQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Vai trò & Phân quyền RBAC"
        description="Quản trị 7 vai trò cốt lõi của ISCMS, vai trò mở rộng và ma trận phân quyền chi tiết."
        actions={
          <PermissionGate permission={PERMISSIONS.ROLE_MANAGE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo vai trò
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={filteredRoles}
        getRowId={(r) => r.id}
        isLoading={rolesQuery.isLoading}
        errorMessage={errObj?.message}
        errorCode={errObj?.code}
        onRetry={() => void rolesQuery.refetch()}
        searchValue={search}
        onSearchChange={setSearch}
        searchPlaceholder="Tìm mã hoặc tên vai trò..."
        emptyTitle="Không tìm thấy vai trò"
        emptyDescription="Thử từ khóa khác hoặc tạo vai trò mới."
      />

      <CreateRoleDialog
        open={createOpen}
        onOpenChange={setCreateOpen}
        permissionGroups={permissionsQuery.data ?? []}
        loading={createMutation.isPending}
        onSubmit={async (values) => {
          await createMutation.mutateAsync(values)
        }}
      />

      <EditRoleDialog
        role={editRole}
        onOpenChange={(open) => !open && setEditRole(null)}
        loading={updateMutation.isPending}
        onSubmit={async (id, values) => {
          await updateMutation.mutateAsync({ id, values })
        }}
      />

      <RolePermissionsDialog
        role={permRole}
        permissionGroups={permissionsQuery.data ?? []}
        onOpenChange={(open) => !open && setPermRole(null)}
        loading={assignPermMutation.isPending}
        onSave={async (id, permissionCodes) => {
          await assignPermMutation.mutateAsync({ id, permissionCodes })
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title={`Xóa vai trò ${deleteTarget?.code}?`}
        description="Vai trò đang được gán cho người dùng hoặc vai trò hệ thống sẽ bị Backend từ chối xóa."
        confirmLabel="Xóa vai trò"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.id)
        }}
      />
    </div>
  )
}
