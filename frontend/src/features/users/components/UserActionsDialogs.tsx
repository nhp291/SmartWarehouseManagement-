import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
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
import { Skeleton } from '@/components/ui/skeleton'
import { formatDateTime } from '@/design-system/tokens'
import { fetchUserLoginHistoryApi, type UserItem } from '@/features/users/api/users.api'
import {
  resetUserPasswordSchema,
  type ResetUserPasswordFormValues,
} from '@/features/users/schemas/user.schemas'
import { SYSTEM_ROLES } from '@/types/auth'

interface AssignRolesDialogProps {
  user: UserItem | null
  availableRoles?: string[]
  onOpenChange: (open: boolean) => void
  loading?: boolean
  onSave: (id: number, roleCodes: string[]) => Promise<void>
}

export function AssignRolesDialog({
  user,
  availableRoles,
  onOpenChange,
  loading = false,
  onSave,
}: AssignRolesDialogProps) {
  const [selected, setSelected] = useState<string[]>([])
  const roleOptions = availableRoles && availableRoles.length > 0
    ? availableRoles
    : [...SYSTEM_ROLES]

  useEffect(() => {
    if (user) {
      setSelected(user.roles)
    }
  }, [user])

  const toggle = (code: string) => {
    setSelected((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code],
    )
  }

  return (
    <Dialog open={Boolean(user)} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Phân vai trò: {user?.username}</DialogTitle>
          <DialogDescription>
            Hệ thống bảo vệ không cho phép gỡ quyền ADMIN khỏi quản trị viên hoạt động cuối cùng.
          </DialogDescription>
        </DialogHeader>

        <div className="grid grid-cols-2 gap-2.5 rounded-xl border p-3.5">
          {roleOptions.map((code) => (
            <label
              key={code}
              className="flex cursor-pointer items-center gap-2 text-xs font-medium"
            >
              <input
                type="checkbox"
                checked={selected.includes(code)}
                onChange={() => toggle(code)}
                className="size-4 rounded border-input accent-primary"
              />
              <span className="truncate">{code}</span>
            </label>
          ))}
        </div>

        <DialogFooter>
          <Button variant="outline" disabled={loading} onClick={() => onOpenChange(false)}>
            Hủy
          </Button>
          <Button
            disabled={loading || selected.length === 0}
            onClick={async () => {
              if (user) await onSave(user.id, selected)
            }}
          >
            {loading && <Loader2 className="size-4 animate-spin" />}
            Lưu vai trò
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

interface ResetPasswordDialogProps {
  user: UserItem | null
  onOpenChange: (open: boolean) => void
  loading?: boolean
  onSubmit: (id: number, newPassword: string) => Promise<void>
}

export function ResetPasswordDialog({
  user,
  onOpenChange,
  loading = false,
  onSubmit,
}: ResetPasswordDialogProps) {
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<ResetUserPasswordFormValues>({
    resolver: zodResolver(resetUserPasswordSchema),
    defaultValues: { newPassword: '' },
  })

  useEffect(() => {
    if (user) {
      reset({ newPassword: '' })
    }
  }, [user, reset])

  return (
    <Dialog open={Boolean(user)} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Đặt lại mật khẩu: {user?.username}</DialogTitle>
          <DialogDescription>
            Mật khẩu mới sẽ có hiệu lực ngay và toàn bộ phiên đăng nhập cũ sẽ bị thu hồi.
          </DialogDescription>
        </DialogHeader>

        <form
          onSubmit={handleSubmit(async (values) => {
            if (user) await onSubmit(user.id, values.newPassword)
          })}
          className="space-y-4"
          noValidate
        >
          <div className="space-y-1.5">
            <Label htmlFor="admin-reset-password">Mật khẩu mới</Label>
            <Input
              id="admin-reset-password"
              type="password"
              placeholder="Tối thiểu 8 ký tự, hoa, thường, số"
              aria-invalid={Boolean(errors.newPassword)}
              {...register('newPassword')}
            />
            {errors.newPassword && (
              <p className="text-xs text-destructive">{errors.newPassword.message}</p>
            )}
          </div>

          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              disabled={loading}
              onClick={() => onOpenChange(false)}
            >
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="size-4 animate-spin" />}
              Đặt lại mật khẩu
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

interface LoginHistoryDialogProps {
  user: UserItem | null
  onOpenChange: (open: boolean) => void
}

export function LoginHistoryDialog({ user, onOpenChange }: LoginHistoryDialogProps) {
  const historyQuery = useQuery({
    queryKey: ['users', user?.id, 'login-history'],
    queryFn: () => fetchUserLoginHistoryApi(user!.id, 0, 20),
    enabled: Boolean(user),
  })

  return (
    <Dialog open={Boolean(user)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>Lịch sử đăng nhập: {user?.username}</DialogTitle>
          <DialogDescription>
            20 sự kiện đăng nhập thành công / thất bại gần nhất từ Audit Log.
          </DialogDescription>
        </DialogHeader>

        <div className="max-h-96 space-y-2 overflow-y-auto pr-1">
          {historyQuery.isLoading ? (
            <div className="space-y-2">
              <Skeleton className="h-12 w-full" />
              <Skeleton className="h-12 w-full" />
              <Skeleton className="h-12 w-full" />
            </div>
          ) : (historyQuery.data?.items.length ?? 0) === 0 ? (
            <p className="py-8 text-center text-sm text-muted-foreground">
              Chưa ghi nhận lịch sử đăng nhập nào.
            </p>
          ) : (
            historyQuery.data?.items.map((item) => (
              <div
                key={item.id}
                className="flex flex-col justify-between gap-1 rounded-lg border px-3 py-2 text-xs sm:flex-row sm:items-center"
              >
                <div className="space-y-0.5">
                  <div className="flex items-center gap-2">
                    <StatusBadge status={item.status} />
                    <span className="font-medium text-foreground">{item.eventType}</span>
                  </div>
                  <p className="text-muted-foreground">{item.detail}</p>
                </div>
                <div className="text-right text-muted-foreground tabular-nums">
                  <p>{item.ipAddress ?? '—'}</p>
                  <p>{formatDateTime(item.createdAt)}</p>
                </div>
              </div>
            ))
          )}
        </div>
      </DialogContent>
    </Dialog>
  )
}
