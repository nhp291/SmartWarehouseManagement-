import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { KeyRound, Laptop, Loader2, LogOut, Shield, Trash2, User } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { z } from 'zod'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { PageHeader } from '@/components/common/PageHeader'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Skeleton } from '@/components/ui/skeleton'
import { formatDateTime } from '@/design-system/tokens'
import { changePasswordApi, logoutAllApi } from '@/features/auth/api/auth.api'
import { passwordPolicySchema } from '@/features/auth/schemas/auth.schemas'
import {
  fetchMyLoginHistoryApi,
  listActiveSessionsApi,
  revokeSessionApi,
  updateProfileApi,
} from '@/features/profile/api/profile.api'
import { normalizeApiError } from '@/lib/axios'
import { useAuthStore } from '@/stores/auth.store'

const profileSchema = z.object({
  email: z.string().trim().email('Email không hợp lệ').max(150),
  fullName: z.string().trim().min(1, 'Họ tên không được để trống').max(150),
  phone: z.string().trim().max(30).optional(),
})

const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Nhập mật khẩu hiện tại'),
    newPassword: passwordPolicySchema,
    confirmPassword: z.string().min(1, 'Xác nhận mật khẩu mới'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'Mật khẩu xác nhận không khớp',
    path: ['confirmPassword'],
  })

type ProfileFormValues = z.infer<typeof profileSchema>
type ChangePasswordFormValues = z.infer<typeof changePasswordSchema>

export function ProfilePage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const user = useAuthStore((s) => s.user)
  const setUser = useAuthStore((s) => s.setUser)
  const clearSession = useAuthStore((s) => s.clearSession)

  const [logoutAllOpen, setLogoutAllOpen] = useState(false)
  const [revokeSessionId, setRevokeSessionId] = useState<number | null>(null)

  const profileForm = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      email: user?.email ?? '',
      fullName: user?.fullName ?? '',
      phone: user?.phone ?? '',
    },
  })

  useEffect(() => {
    if (user) {
      profileForm.reset({
        email: user.email,
        fullName: user.fullName,
        phone: user.phone ?? '',
      })
    }
  }, [user, profileForm])

  const passwordForm = useForm<ChangePasswordFormValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  })

  const sessionsQuery = useQuery({
    queryKey: ['auth', 'sessions'],
    queryFn: listActiveSessionsApi,
  })

  const historyQuery = useQuery({
    queryKey: ['auth', 'login-history'],
    queryFn: () => fetchMyLoginHistoryApi(0, 10),
  })

  const updateProfileMutation = useMutation({
    mutationFn: updateProfileApi,
    onSuccess: (updated) => {
      setUser(updated)
      toast.success('Đã cập nhật hồ sơ cá nhân')
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const changePasswordMutation = useMutation({
    mutationFn: changePasswordApi,
    onSuccess: () => {
      passwordForm.reset()
      toast.success('Đổi mật khẩu thành công. Các phiên đăng nhập khác đã bị thu hồi.')
      void queryClient.invalidateQueries({ queryKey: ['auth', 'sessions'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const revokeSessionMutation = useMutation({
    mutationFn: revokeSessionApi,
    onSuccess: () => {
      toast.success('Đã thu hồi phiên đăng nhập')
      setRevokeSessionId(null)
      void queryClient.invalidateQueries({ queryKey: ['auth', 'sessions'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const logoutAllMutation = useMutation({
    mutationFn: logoutAllApi,
    onSuccess: () => {
      clearSession()
      toast.success('Đã đăng xuất khỏi tất cả thiết bị')
      navigate('/login', { replace: true })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  return (
    <div className="space-y-6">
      <PageHeader
        title="Hồ sơ cá nhân & Bảo mật"
        description="Cập nhật thông tin tài khoản, đổi mật khẩu và quản lý các phiên đăng nhập đang hoạt động."
      />

      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <User className="size-4 text-primary" />
              Thông tin tài khoản
            </CardTitle>
            <CardDescription>
              Username: <span className="font-mono font-medium">@{user?.username}</span>
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="flex flex-wrap items-center gap-1.5">
              {user?.roles.map((r) => (
                <Badge key={r} variant="secondary">
                  <Shield className="mr-1 size-3" />
                  {r}
                </Badge>
              ))}
              {user && <StatusBadge status={user.status} />}
            </div>

            <form
              onSubmit={profileForm.handleSubmit(async (values) => {
                await updateProfileMutation.mutateAsync(values)
              })}
              className="space-y-3"
              noValidate
            >
              <div className="space-y-1.5">
                <Label htmlFor="prof-email">Email</Label>
                <Input id="prof-email" type="email" {...profileForm.register('email')} />
                {profileForm.formState.errors.email && (
                  <p className="text-xs text-destructive">
                    {profileForm.formState.errors.email.message}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="prof-name">Họ và tên</Label>
                <Input id="prof-name" {...profileForm.register('fullName')} />
                {profileForm.formState.errors.fullName && (
                  <p className="text-xs text-destructive">
                    {profileForm.formState.errors.fullName.message}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="prof-phone">Số điện thoại</Label>
                <Input id="prof-phone" {...profileForm.register('phone')} />
              </div>

              <Button type="submit" disabled={updateProfileMutation.isPending}>
                {updateProfileMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Lưu thông tin
              </Button>
            </form>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <KeyRound className="size-4 text-primary" />
              Đổi mật khẩu
            </CardTitle>
            <CardDescription>
              Mật khẩu tối thiểu 8 ký tự, bao gồm chữ hoa, chữ thường và chữ số.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form
              onSubmit={passwordForm.handleSubmit(async (values) => {
                await changePasswordMutation.mutateAsync({
                  currentPassword: values.currentPassword,
                  newPassword: values.newPassword,
                })
              })}
              className="space-y-3"
              noValidate
            >
              <div className="space-y-1.5">
                <Label htmlFor="pwd-current">Mật khẩu hiện tại</Label>
                <Input
                  id="pwd-current"
                  type="password"
                  autoComplete="current-password"
                  {...passwordForm.register('currentPassword')}
                />
                {passwordForm.formState.errors.currentPassword && (
                  <p className="text-xs text-destructive">
                    {passwordForm.formState.errors.currentPassword.message}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="pwd-new">Mật khẩu mới</Label>
                <Input
                  id="pwd-new"
                  type="password"
                  autoComplete="new-password"
                  {...passwordForm.register('newPassword')}
                />
                {passwordForm.formState.errors.newPassword && (
                  <p className="text-xs text-destructive">
                    {passwordForm.formState.errors.newPassword.message}
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="pwd-confirm">Xác nhận mật khẩu mới</Label>
                <Input
                  id="pwd-confirm"
                  type="password"
                  autoComplete="new-password"
                  {...passwordForm.register('confirmPassword')}
                />
                {passwordForm.formState.errors.confirmPassword && (
                  <p className="text-xs text-destructive">
                    {passwordForm.formState.errors.confirmPassword.message}
                  </p>
                )}
              </div>

              <Button type="submit" disabled={changePasswordMutation.isPending}>
                {changePasswordMutation.isPending && <Loader2 className="size-4 animate-spin" />}
                Cập nhật mật khẩu
              </Button>
            </form>
          </CardContent>
        </Card>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader className="flex flex-row items-center justify-between gap-2">
            <div>
              <CardTitle className="flex items-center gap-2">
                <Laptop className="size-4 text-primary" />
                Phiên đăng nhập đang hoạt động
              </CardTitle>
              <CardDescription>
                Quản lý refresh token của tài khoản hiện tại
              </CardDescription>
            </div>
            <Button variant="destructive" size="xs" onClick={() => setLogoutAllOpen(true)}>
              <LogOut className="size-3.5" />
              Đăng xuất tất cả
            </Button>
          </CardHeader>
          <CardContent>
            {sessionsQuery.isLoading ? (
              <div className="space-y-2">
                <Skeleton className="h-12 w-full" />
                <Skeleton className="h-12 w-full" />
              </div>
            ) : (sessionsQuery.data?.length ?? 0) === 0 ? (
              <p className="py-6 text-center text-sm text-muted-foreground">
                Không có phiên hoạt động.
              </p>
            ) : (
              <div className="space-y-2.5">
                {sessionsQuery.data?.map((sess) => (
                  <div
                    key={sess.id}
                    className="flex items-start justify-between gap-3 rounded-lg border px-3 py-2.5 text-xs"
                  >
                    <div className="min-w-0 space-y-0.5">
                      <p className="truncate font-medium text-foreground">
                        {sess.userAgent ?? 'Unknown device'}
                      </p>
                      <p className="text-muted-foreground tabular-nums">
                        IP: {sess.ipAddress ?? '—'} · Tạo lúc {formatDateTime(sess.createdAt)}
                      </p>
                      <p className="text-muted-foreground/80 tabular-nums">
                        Hết hạn: {formatDateTime(sess.expiresAt)}
                      </p>
                    </div>
                    <Button
                      variant="ghost"
                      size="icon-xs"
                      aria-label="Thu hồi phiên"
                      onClick={() => setRevokeSessionId(sess.id)}
                    >
                      <Trash2 className="size-3.5 text-destructive" />
                    </Button>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Lịch sử đăng nhập cá nhân</CardTitle>
            <CardDescription>10 lần xác thực gần nhất trên tài khoản</CardDescription>
          </CardHeader>
          <CardContent>
            {historyQuery.isLoading ? (
              <div className="space-y-2">
                <Skeleton className="h-12 w-full" />
                <Skeleton className="h-12 w-full" />
              </div>
            ) : (historyQuery.data?.items.length ?? 0) === 0 ? (
              <p className="py-6 text-center text-sm text-muted-foreground">
                Chưa có lịch sử đăng nhập.
              </p>
            ) : (
              <div className="space-y-2">
                {historyQuery.data?.items.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center justify-between gap-2 rounded-lg border px-3 py-2 text-xs"
                  >
                    <div className="min-w-0 space-y-0.5">
                      <div className="flex items-center gap-2">
                        <StatusBadge status={item.status} />
                        <span className="font-medium text-foreground">{item.eventType}</span>
                      </div>
                      <p className="truncate text-muted-foreground">{item.detail}</p>
                    </div>
                    <div className="shrink-0 text-right text-muted-foreground tabular-nums">
                      <p>{item.ipAddress ?? '—'}</p>
                      <p>{formatDateTime(item.createdAt)}</p>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      <ConfirmDialog
        open={revokeSessionId !== null}
        onOpenChange={(open) => !open && setRevokeSessionId(null)}
        title="Thu hồi phiên đăng nhập này?"
        description="Thiết bị sử dụng phiên này sẽ không thể làm mới access token."
        confirmLabel="Thu hồi"
        destructive
        loading={revokeSessionMutation.isPending}
        onConfirm={() => {
          if (revokeSessionId !== null) {
            revokeSessionMutation.mutate(revokeSessionId)
          }
        }}
      />

      <ConfirmDialog
        open={logoutAllOpen}
        onOpenChange={setLogoutAllOpen}
        title="Đăng xuất khỏi tất cả thiết bị?"
        description="Tất cả phiên đang hoạt động (bao gồm phiên hiện tại) sẽ bị thu hồi và bạn sẽ cần đăng nhập lại."
        confirmLabel="Đăng xuất tất cả"
        destructive
        loading={logoutAllMutation.isPending}
        onConfirm={() => logoutAllMutation.mutate()}
      />
    </div>
  )
}
