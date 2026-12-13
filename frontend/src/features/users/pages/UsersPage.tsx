import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  History,
  KeyRound,
  Lock,
  MoreHorizontal,
  Pencil,
  Plus,
  Shield,
  Unlock,
  UserX,
} from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn, type DataTableSort } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Badge } from '@/components/ui/badge'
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
  AssignRolesDialog,
  LoginHistoryDialog,
  ResetPasswordDialog,
} from '@/features/users/components/UserActionsDialogs'
import { CreateUserDialog, EditUserDialog } from '@/features/users/components/UserFormDialog'
import {
  assignUserRolesApi,
  createUserApi,
  listUsersApi,
  resetUserPasswordApi,
  updateUserApi,
  updateUserStatusApi,
  type UserItem,
} from '@/features/users/api/users.api'
import { apiClient, normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import type { ApiResponse } from '@/types/api'
import { SYSTEM_ROLES, type UserStatus } from '@/types/auth'

interface RoleSummary {
  code: string
}

export function UsersPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const currentUser = useAuthStore((s) => s.user)

  const [keyword, setKeyword] = useState('')
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('')
  const [roleFilter, setRoleFilter] = useState('')
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState<DataTableSort>({ field: 'id', direction: 'asc' })

  const [createOpen, setCreateOpen] = useState(false)
  const [editUser, setEditUser] = useState<UserItem | null>(null)
  const [rolesUser, setRolesUser] = useState<UserItem | null>(null)
  const [resetUser, setResetUser] = useState<UserItem | null>(null)
  const [historyUser, setHistoryUser] = useState<UserItem | null>(null)
  const [statusTarget, setStatusTarget] = useState<{
    user: UserItem
    nextStatus: UserStatus
  } | null>(null)

  const rolesQuery = useQuery({
    queryKey: ['roles', 'codes'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<RoleSummary[]>>('/roles')
      return res.data.data.map((r) => r.code)
    },
    enabled: hasPermission(PERMISSIONS.ROLE_READ),
  })

  const availableRoles = rolesQuery.data ?? [...SYSTEM_ROLES]

  const usersQuery = useQuery({
    queryKey: ['users', { keyword, statusFilter, roleFilter, page, sort }],
    queryFn: () =>
      listUsersApi({
        keyword: keyword.trim() || undefined,
        status: statusFilter,
        roleCode: roleFilter || undefined,
        page,
        size: 15,
        sort: `${sort.field},${sort.direction}`,
      }),
  })

  const createMutation = useMutation({
    mutationFn: createUserApi,
    onSuccess: () => {
      toast.success('Đã tạo tài khoản người dùng mới')
      setCreateOpen(false)
      void queryClient.invalidateQueries({ queryKey: ['users'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, values }: { id: number; values: { email: string; fullName: string; phone?: string } }) =>
      updateUserApi(id, values),
    onSuccess: () => {
      toast.success('Đã cập nhật thông tin người dùng')
      setEditUser(null)
      void queryClient.invalidateQueries({ queryKey: ['users'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: UserStatus }) =>
      updateUserStatusApi(id, status),
    onSuccess: (_, vars) => {
      toast.success(`Đã chuyển trạng thái tài khoản sang ${vars.status}`)
      setStatusTarget(null)
      void queryClient.invalidateQueries({ queryKey: ['users'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const rolesMutation = useMutation({
    mutationFn: ({ id, roleCodes }: { id: number; roleCodes: string[] }) =>
      assignUserRolesApi(id, roleCodes),
    onSuccess: () => {
      toast.success('Đã cập nhật vai trò người dùng')
      setRolesUser(null)
      void queryClient.invalidateQueries({ queryKey: ['users'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const resetPwdMutation = useMutation({
    mutationFn: ({ id, newPassword }: { id: number; newPassword: string }) =>
      resetUserPasswordApi(id, newPassword),
    onSuccess: () => {
      toast.success('Đã đặt lại mật khẩu cho tài khoản')
      setResetUser(null)
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const columns: readonly DataTableColumn<UserItem>[] = [
    {
      key: 'username',
      header: 'Tài khoản',
      sortable: true,
      render: (row) => (
        <div>
          <p className="font-medium text-foreground">{row.fullName}</p>
          <p className="font-mono text-xs text-muted-foreground">@{row.username}</p>
        </div>
      ),
    },
    {
      key: 'email',
      header: 'Liên hệ',
      sortable: true,
      render: (row) => (
        <div className="text-xs">
          <p className="text-foreground">{row.email}</p>
          <p className="text-muted-foreground">{row.phone ?? '—'}</p>
        </div>
      ),
    },
    {
      key: 'roles',
      header: 'Vai trò',
      render: (row) => (
        <div className="flex flex-wrap gap-1">
          {row.roles.map((r) => (
            <Badge key={r} variant="secondary" className="text-[11px]">
              {r}
            </Badge>
          ))}
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Trạng thái',
      sortable: true,
      render: (row) => <StatusBadge status={row.status} />,
    },
    {
      key: 'updatedAt',
      header: 'Cập nhật',
      sortable: true,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">
          {formatDateTime(row.updatedAt)}
        </span>
      ),
    },
    {
      key: 'actions',
      header: '',
      className: 'text-right w-12',
      render: (row) => {
        const isSelf = currentUser?.id === row.id
        return (
          <DropdownMenu>
            <DropdownMenuTrigger
              aria-label={`Thao tác ${row.username}`}
              className="inline-flex size-8 items-center justify-center rounded-lg hover:bg-muted"
            >
              <MoreHorizontal className="size-4" />
            </DropdownMenuTrigger>
            <DropdownMenuContent>
              {hasPermission(PERMISSIONS.USER_UPDATE) && (
                <DropdownMenuItem onClick={() => setEditUser(row)}>
                  <Pencil className="size-4 text-muted-foreground" />
                  Chỉnh sửa hồ sơ
                </DropdownMenuItem>
              )}
              {hasPermission(PERMISSIONS.USER_ROLE_ASSIGN) && (
                <DropdownMenuItem onClick={() => setRolesUser(row)}>
                  <Shield className="size-4 text-muted-foreground" />
                  Phân vai trò
                </DropdownMenuItem>
              )}
              {hasPermission(PERMISSIONS.USER_RESET_PASSWORD) && (
                <DropdownMenuItem onClick={() => setResetUser(row)}>
                  <KeyRound className="size-4 text-muted-foreground" />
                  Đặt lại mật khẩu
                </DropdownMenuItem>
              )}
              <DropdownMenuItem onClick={() => setHistoryUser(row)}>
                <History className="size-4 text-muted-foreground" />
                Lịch sử đăng nhập
              </DropdownMenuItem>
              {hasPermission(PERMISSIONS.USER_LOCK) && !isSelf && (
                <>
                  <DropdownMenuSeparator />
                  {row.status !== 'ACTIVE' && (
                    <DropdownMenuItem
                      onClick={() => setStatusTarget({ user: row, nextStatus: 'ACTIVE' })}
                    >
                      <Unlock className="size-4 text-success" />
                      Kích hoạt lại (ACTIVE)
                    </DropdownMenuItem>
                  )}
                  {row.status !== 'LOCKED' && (
                    <DropdownMenuItem
                      destructive
                      onClick={() => setStatusTarget({ user: row, nextStatus: 'LOCKED' })}
                    >
                      <Lock className="size-4" />
                      Khóa tài khoản (LOCKED)
                    </DropdownMenuItem>
                  )}
                  {row.status !== 'INACTIVE' && (
                    <DropdownMenuItem
                      destructive
                      onClick={() => setStatusTarget({ user: row, nextStatus: 'INACTIVE' })}
                    >
                      <UserX className="size-4" />
                      Vô hiệu hóa (INACTIVE)
                    </DropdownMenuItem>
                  )}
                </>
              )}
            </DropdownMenuContent>
          </DropdownMenu>
        )
      },
    },
  ]

  const errorObj = usersQuery.error ? normalizeApiError(usersQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý người dùng"
        description="Quản trị tài khoản nhân viên, vai trò RBAC và trạng thái truy cập hệ thống."
        actions={
          <PermissionGate permission={PERMISSIONS.USER_CREATE}>
            <Button onClick={() => setCreateOpen(true)}>
              <Plus className="size-4" />
              Tạo tài khoản
            </Button>
          </PermissionGate>
        }
      />

      <DataTable
        columns={columns}
        rows={usersQuery.data?.items ?? []}
        getRowId={(r) => r.id}
        isLoading={usersQuery.isLoading}
        errorMessage={errorObj?.message}
        errorCode={errorObj?.code}
        onRetry={() => void usersQuery.refetch()}
        searchValue={keyword}
        onSearchChange={(val) => {
          setKeyword(val)
          setPage(0)
        }}
        searchPlaceholder="Tìm username, email, họ tên..."
        filterSlot={
          <>
            <div className="w-40">
              <Select
                aria-label="Lọc trạng thái"
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as UserStatus | '')
                  setPage(0)
                }}
              >
                <option value="">Tất cả trạng thái</option>
                <option value="ACTIVE">ACTIVE</option>
                <option value="LOCKED">LOCKED</option>
                <option value="INACTIVE">INACTIVE</option>
              </Select>
            </div>
            <div className="w-44">
              <Select
                aria-label="Lọc vai trò"
                value={roleFilter}
                onChange={(e) => {
                  setRoleFilter(e.target.value)
                  setPage(0)
                }}
              >
                <option value="">Tất cả vai trò</option>
                {availableRoles.map((code) => (
                  <option key={code} value={code}>
                    {code}
                  </option>
                ))}
              </Select>
            </div>
          </>
        }
        sort={sort}
        onSortChange={(nextSort) => {
          setSort(nextSort)
          setPage(0)
        }}
        page={usersQuery.data?.page ?? page}
        size={usersQuery.data?.size ?? 15}
        totalElements={usersQuery.data?.totalElements ?? 0}
        totalPages={usersQuery.data?.totalPages ?? 1}
        onPageChange={setPage}
        emptyTitle="Chưa có người dùng phù hợp"
        emptyDescription="Thử xóa bộ lọc tìm kiếm hoặc tạo tài khoản mới."
      />

      <CreateUserDialog
        open={createOpen}
        onOpenChange={setCreateOpen}
        availableRoles={availableRoles}
        loading={createMutation.isPending}
        onSubmit={async (values) => {
          await createMutation.mutateAsync(values)
        }}
      />

      <EditUserDialog
        user={editUser}
        onOpenChange={(open) => !open && setEditUser(null)}
        loading={updateMutation.isPending}
        onSubmit={async (id, values) => {
          await updateMutation.mutateAsync({ id, values })
        }}
      />

      <AssignRolesDialog
        user={rolesUser}
        availableRoles={availableRoles}
        onOpenChange={(open) => !open && setRolesUser(null)}
        loading={rolesMutation.isPending}
        onSave={async (id, roleCodes) => {
          await rolesMutation.mutateAsync({ id, roleCodes })
        }}
      />

      <ResetPasswordDialog
        user={resetUser}
        onOpenChange={(open) => !open && setResetUser(null)}
        loading={resetPwdMutation.isPending}
        onSubmit={async (id, newPassword) => {
          await resetPwdMutation.mutateAsync({ id, newPassword })
        }}
      />

      <LoginHistoryDialog
        user={historyUser}
        onOpenChange={(open) => !open && setHistoryUser(null)}
      />

      <ConfirmDialog
        open={Boolean(statusTarget)}
        onOpenChange={(open) => !open && setStatusTarget(null)}
        title={`Xác nhận chuyển trạng thái ${statusTarget?.user.username}?`}
        description={`Tài khoản sẽ chuyển sang trạng thái ${statusTarget?.nextStatus}. Nếu khóa hoặc vô hiệu hóa, toàn bộ phiên đang hoạt động của tài khoản sẽ bị thu hồi.`}
        confirmLabel={`Chuyển sang ${statusTarget?.nextStatus ?? ''}`}
        destructive={statusTarget?.nextStatus !== 'ACTIVE'}
        loading={statusMutation.isPending}
        onConfirm={() => {
          if (statusTarget) {
            statusMutation.mutate({
              id: statusTarget.user.id,
              status: statusTarget.nextStatus,
            })
          }
        }}
      />
    </div>
  )
}
