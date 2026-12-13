import { useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft, CheckCircle2, Loader2, Mail } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { forgotPasswordApi } from '@/features/auth/api/auth.api'
import { AuthLayout } from '@/features/auth/components/AuthLayout'
import {
  forgotPasswordSchema,
  type ForgotPasswordFormValues,
} from '@/features/auth/schemas/auth.schemas'
import { normalizeApiError } from '@/lib/axios'
import type { ForgotPasswordResponse } from '@/types/auth'

export function ForgotPasswordPage() {
  const [result, setResult] = useState<ForgotPasswordResponse | null>(null)
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
  })

  const onSubmit = async (values: ForgotPasswordFormValues) => {
    setServerError(null)
    try {
      const response = await forgotPasswordApi(values)
      setResult(response)
      toast.success('Yêu cầu khôi phục mật khẩu đã được ghi nhận')
    } catch (err) {
      const apiErr = normalizeApiError(err)
      setServerError(apiErr.message)
      toast.error(apiErr.message)
    }
  }

  return (
    <AuthLayout
      title="Khôi phục mật khẩu"
      subtitle="Nhập email tài khoản để nhận hướng dẫn đặt lại mật khẩu."
    >
      {result ? (
        <div className="space-y-4 rounded-xl border bg-card p-5">
          <div className="flex items-start gap-3">
            <CheckCircle2 className="mt-0.5 size-5 shrink-0 text-success" />
            <div className="space-y-1.5 text-sm">
              <p className="font-medium text-foreground">{result.message}</p>
              {result.resetToken && (
                <div className="rounded-lg border bg-muted/50 p-3 text-xs">
                  <p className="font-medium text-muted-foreground">
                    Dev Reset Token (chỉ hiển thị ở môi trường dev):
                  </p>
                  <code className="mt-1 block break-all font-mono text-foreground">
                    {result.resetToken}
                  </code>
                  <Link
                    to={`/reset-password?token=${encodeURIComponent(result.resetToken)}`}
                    className="mt-2 inline-block font-medium text-primary hover:underline"
                  >
                    Tiếp tục đặt lại mật khẩu →
                  </Link>
                </div>
              )}
            </div>
          </div>

          <Link
            to="/login"
            className="inline-flex items-center gap-1.5 text-sm font-medium text-primary hover:underline"
          >
            <ArrowLeft className="size-4" />
            Quay lại đăng nhập
          </Link>
        </div>
      ) : (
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
            <Label htmlFor="email">Email tài khoản</Label>
            <Input
              id="email"
              type="email"
              autoComplete="email"
              placeholder="user@iscms.local"
              aria-invalid={Boolean(errors.email)}
              {...register('email')}
            />
            {errors.email && (
              <p className="text-xs text-destructive">{errors.email.message}</p>
            )}
          </div>

          <Button type="submit" className="w-full" size="lg" disabled={isSubmitting}>
            {isSubmitting ? (
              <Loader2 className="size-4 animate-spin" />
            ) : (
              <Mail className="size-4" />
            )}
            {isSubmitting ? 'Đang gửi yêu cầu...' : 'Gửi yêu cầu khôi phục'}
          </Button>

          <div className="text-center">
            <Link
              to="/login"
              className="inline-flex items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground"
            >
              <ArrowLeft className="size-3.5" />
              Quay lại đăng nhập
            </Link>
          </div>
        </form>
      )}
    </AuthLayout>
  )
}
