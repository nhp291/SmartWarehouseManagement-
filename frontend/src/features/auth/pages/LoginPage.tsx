import { useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { Eye, EyeOff, Loader2, LockKeyhole } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { loginApi } from '@/features/auth/api/auth.api'
import { AuthLayout } from '@/features/auth/components/AuthLayout'
import { loginSchema, type LoginFormValues } from '@/features/auth/schemas/auth.schemas'
import { normalizeApiError } from '@/lib/axios'
import { useAuthStore } from '@/stores/auth.store'

interface LocationState {
  from?: { pathname?: string }
}

export function LoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated)
  const isBootstrapping = useAuthStore((s) => s.isBootstrapping)
  const setSession = useAuthStore((s) => s.setSession)

  const [showPassword, setShowPassword] = useState(false)
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { identifier: '', password: '' },
  })

  if (!isBootstrapping && isAuthenticated) {
    return <Navigate to="/dashboard" replace />
  }

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null)
    try {
      const authData = await loginApi(values)
      setSession(authData)
      toast.success(`Chào mừng trở lại, ${authData.user.fullName}`)
      const target = (location.state as LocationState | null)?.from?.pathname
      navigate(target && target !== '/login' ? target : '/dashboard', { replace: true })
    } catch (err) {
      const apiErr = normalizeApiError(err)
      const message =
        apiErr.code === 'ERR_ACCOUNT_LOCKED'
          ? 'Tài khoản đang bị khóa tạm thời hoặc vô hiệu hóa. Vui lòng thử lại sau hoặc liên hệ quản trị viên.'
          : apiErr.message
      setServerError(message)
      toast.error(message)
    }
  }

  return (
    <AuthLayout
      title="Đăng nhập hệ thống"
      subtitle="Sử dụng tài khoản nội bộ (username hoặc email) để truy cập ISCMS."
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        {serverError && (
          <div
            role="alert"
            className="rounded-lg border border-destructive/30 bg-destructive/10 px-3.5 py-2.5 text-sm text-destructive"
          >
            {serverError}
          </div>
        )}

        <div className="space-y-1.5">
          <Label htmlFor="identifier">Tên đăng nhập hoặc Email</Label>
          <Input
            id="identifier"
            autoComplete="username"
            placeholder="admin hoặc admin@iscms.local"
            aria-invalid={Boolean(errors.identifier)}
            {...register('identifier')}
          />
          {errors.identifier && (
            <p className="text-xs text-destructive">{errors.identifier.message}</p>
          )}
        </div>

        <div className="space-y-1.5">
          <div className="flex items-center justify-between">
            <Label htmlFor="password">Mật khẩu</Label>
            <Link
              to="/forgot-password"
              className="text-xs font-medium text-primary hover:underline"
            >
              Quên mật khẩu?
            </Link>
          </div>
          <div className="relative">
            <Input
              id="password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              placeholder="Nhập mật khẩu"
              aria-invalid={Boolean(errors.password)}
              className="pr-10"
              {...register('password')}
            />
            <button
              type="button"
              aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              onClick={() => setShowPassword((prev) => !prev)}
              className="absolute top-1/2 right-2.5 -translate-y-1/2 rounded p-1 text-muted-foreground hover:text-foreground"
            >
              {showPassword ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
            </button>
          </div>
          {errors.password && (
            <p className="text-xs text-destructive">{errors.password.message}</p>
          )}
        </div>

        <Button type="submit" className="w-full" size="lg" disabled={isSubmitting}>
          {isSubmitting ? (
            <Loader2 className="size-4 animate-spin" />
          ) : (
            <LockKeyhole className="size-4" />
          )}
          {isSubmitting ? 'Đang xác thực...' : 'Đăng nhập'}
        </Button>
      </form>
    </AuthLayout>
  )
}
