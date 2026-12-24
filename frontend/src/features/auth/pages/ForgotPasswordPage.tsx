import { useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import {
  ArrowLeft,
  CheckCircle2,
  Eye,
  EyeOff,
  KeyRound,
  Loader2,
  Lock,
  Mail,
  ShieldCheck,
} from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  forgotPasswordApi,
  resetPasswordApi,
  verifyResetTokenApi,
} from '@/features/auth/api/auth.api'
import { AuthLayout } from '@/features/auth/components/AuthLayout'
import {
  forgotPasswordSchema,
  type ForgotPasswordFormValues,
} from '@/features/auth/schemas/auth.schemas'
import { normalizeApiError } from '@/lib/axios'

type Step = 'EMAIL' | 'OTP' | 'NEW_PASSWORD' | 'DONE'

export function ForgotPasswordPage() {
  const navigate = useNavigate()
  const [step, setStep] = useState<Step>('EMAIL')
  const [targetEmail, setTargetEmail] = useState('')
  const [infoMessage, setInfoMessage] = useState<string | null>(null)
  const [devCode, setDevCode] = useState<string | null>(null)
  const [otpCode, setOtpCode] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
  })

  // Step 1: Request 6-digit OTP email
  const onRequestOtp = async (values: ForgotPasswordFormValues) => {
    setServerError(null)
    try {
      const response = await forgotPasswordApi(values)
      setTargetEmail(values.email.trim())
      setInfoMessage(response.message)
      setDevCode(response.resetToken ?? null)
      setOtpCode('')
      setStep('OTP')
      toast.success('Đã gửi mã xác nhận về email của bạn')
    } catch (err) {
      const apiErr = normalizeApiError(err)
      setServerError(apiErr.message)
      toast.error(apiErr.message)
    }
  }

  // Step 2: Verify 6-digit OTP before showing password reset form
  const onVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault()
    const trimmed = otpCode.trim()
    if (!trimmed) {
      setServerError('Vui lòng nhập mã xác nhận đã gửi về email')
      return
    }
    setServerError(null)
    setSubmitting(true)
    try {
      await verifyResetTokenApi(trimmed)
      setStep('NEW_PASSWORD')
      toast.success('Mã xác nhận hợp lệ! Vui lòng nhập mật khẩu mới.')
    } catch (err) {
      const apiErr = normalizeApiError(err)
      setServerError(apiErr.message || 'Mã xác nhận không đúng hoặc đã hết hạn')
      toast.error(apiErr.message || 'Mã xác nhận không đúng hoặc đã hết hạn')
    } finally {
      setSubmitting(false)
    }
  }

  // Step 3: Set new password
  const onResetPassword = async (e: React.FormEvent) => {
    e.preventDefault()
    setServerError(null)
    if (newPassword.length < 8) {
      setServerError('Mật khẩu mới phải có ít nhất 8 ký tự')
      return
    }
    if (newPassword !== confirmPassword) {
      setServerError('Mật khẩu xác nhận không khớp')
      return
    }
    setSubmitting(true)
    try {
      await resetPasswordApi({ token: otpCode.trim(), newPassword })
      setStep('DONE')
      toast.success('Đặt lại mật khẩu thành công!')
    } catch (err) {
      const apiErr = normalizeApiError(err)
      setServerError(apiErr.message)
      toast.error(apiErr.message)
    } finally {
      setSubmitting(false)
    }
  }

  const handleResend = async () => {
    if (!targetEmail || submitting) return
    setServerError(null)
    setSubmitting(true)
    try {
      const res = await forgotPasswordApi({ email: targetEmail })
      setInfoMessage(res.message)
      setDevCode(res.resetToken ?? null)
      toast.success('Đã gửi lại mã xác nhận mới')
    } catch (err) {
      const apiErr = normalizeApiError(err)
      setServerError(apiErr.message)
      toast.error(apiErr.message)
    } finally {
      setSubmitting(false)
    }
  }

  const subtitleByStep: Record<Step, string> = {
    EMAIL: 'Nhập email tài khoản để nhận mã xác nhận 6 chữ số.',
    OTP: `Nhập mã xác nhận 6 chữ số đã được gửi tới ${targetEmail}.`,
    NEW_PASSWORD: 'Mã xác nhận hợp lệ. Hãy thiết lập mật khẩu mới cho tài khoản.',
    DONE: 'Mật khẩu đã được cập nhật thành công.',
  }

  return (
    <AuthLayout title="Khôi phục mật khẩu" subtitle={subtitleByStep[step]}>
      {/* Step indicator */}
      {step !== 'DONE' && (
        <div className="mb-4 flex items-center justify-between gap-2 text-xs">
          {[
            { key: 'EMAIL', label: '1. Nhập Email' },
            { key: 'OTP', label: '2. Nhập mã OTP' },
            { key: 'NEW_PASSWORD', label: '3. Mật khẩu mới' },
          ].map((item, idx) => {
            const currentIdx = step === 'EMAIL' ? 0 : step === 'OTP' ? 1 : 2
            const active = idx === currentIdx
            const completed = idx < currentIdx
            return (
              <div
                key={item.key}
                className={`flex-1 rounded-lg border px-2 py-1.5 text-center font-medium transition-colors ${
                  active
                    ? 'border-primary bg-primary/10 text-primary'
                    : completed
                      ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-700 dark:text-emerald-400'
                      : 'border-border bg-muted/40 text-muted-foreground'
                }`}
              >
                {item.label}
              </div>
            )
          })}
        </div>
      )}

      {serverError && (
        <div
          role="alert"
          className="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3.5 py-2.5 text-sm text-destructive"
        >
          {serverError}
        </div>
      )}

      {/* STEP 1: EMAIL */}
      {step === 'EMAIL' && (
        <form onSubmit={handleSubmit(onRequestOtp)} className="space-y-4" noValidate>
          <div className="space-y-1.5">
            <Label htmlFor="email">Email tài khoản</Label>
            <Input
              id="email"
              type="email"
              autoComplete="email"
              placeholder="your-email@gmail.com"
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
            {isSubmitting ? 'Đang gửi mã...' : 'Gửi mã xác nhận về Email'}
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

      {/* STEP 2: ENTER OTP */}
      {step === 'OTP' && (
        <form onSubmit={onVerifyOtp} className="space-y-4" noValidate>
          {infoMessage && (
            <div className="rounded-lg border border-primary/25 bg-primary/5 px-3.5 py-2.5 text-xs text-foreground">
              {infoMessage}
            </div>
          )}

          {devCode && (
            <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 p-3 text-xs">
              <p className="font-medium text-amber-800 dark:text-amber-300">
                Chế độ Dev (chưa cấu hình Gmail SMTP) — Mã OTP của bạn:
              </p>
              <code className="mt-1 block font-mono text-lg font-bold tracking-[0.35em] text-foreground">
                {devCode}
              </code>
            </div>
          )}

          <div className="space-y-1.5">
            <Label htmlFor="otpCode">Mã xác nhận (6 chữ số)</Label>
            <Input
              id="otpCode"
              type="text"
              inputMode="numeric"
              maxLength={6}
              autoFocus
              placeholder="Nhập 6 chữ số (VD: 482915)"
              value={otpCode}
              onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
              className="text-center font-mono text-lg tracking-[0.35em] placeholder:font-sans placeholder:text-sm placeholder:tracking-normal"
            />
          </div>

          <Button type="submit" className="w-full" size="lg" disabled={submitting}>
            {submitting ? (
              <Loader2 className="size-4 animate-spin" />
            ) : (
              <ShieldCheck className="size-4" />
            )}
            {submitting ? 'Đang kiểm tra mã...' : 'Xác nhận mã'}
          </Button>

          <div className="flex items-center justify-between text-xs">
            <button
              type="button"
              onClick={() => {
                setServerError(null)
                setStep('EMAIL')
              }}
              className="text-muted-foreground hover:text-foreground"
            >
              ← Đổi email khác
            </button>
            <button
              type="button"
              disabled={submitting}
              onClick={handleResend}
              className="font-medium text-primary hover:underline"
            >
              Gửi lại mã mới
            </button>
          </div>
        </form>
      )}

      {/* STEP 3: NEW PASSWORD */}
      {step === 'NEW_PASSWORD' && (
        <form onSubmit={onResetPassword} className="space-y-4" noValidate>
          <div className="space-y-1.5">
            <Label htmlFor="newPassword">Mật khẩu mới</Label>
            <div className="relative">
              <Input
                id="newPassword"
                type={showPassword ? 'text' : 'password'}
                autoFocus
                placeholder="Tối thiểu 8 ký tự (chữ hoa, thường, số, ký tự đặc biệt)"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                className="pr-10"
              />
              <button
                type="button"
                tabIndex={-1}
                onClick={() => setShowPassword((v) => !v)}
                className="absolute inset-y-0 right-0 flex items-center px-3 text-muted-foreground hover:text-foreground"
              >
                {showPassword ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
              </button>
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="confirmPassword">Xác nhận mật khẩu mới</Label>
            <Input
              id="confirmPassword"
              type={showPassword ? 'text' : 'password'}
              placeholder="Nhập lại mật khẩu mới"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
            />
          </div>

          <Button type="submit" className="w-full" size="lg" disabled={submitting}>
            {submitting ? (
              <Loader2 className="size-4 animate-spin" />
            ) : (
              <KeyRound className="size-4" />
            )}
            {submitting ? 'Đang cập nhật...' : 'Cập nhật mật khẩu mới'}
          </Button>
        </form>
      )}

      {/* STEP 4: SUCCESS */}
      {step === 'DONE' && (
        <div className="space-y-4 rounded-xl border bg-card p-5 text-center">
          <div className="mx-auto flex size-12 items-center justify-center rounded-full bg-emerald-500/15 text-emerald-600">
            <CheckCircle2 className="size-6" />
          </div>
          <div className="space-y-1">
            <p className="text-base font-semibold text-foreground">
              Đổi mật khẩu thành công!
            </p>
            <p className="text-xs text-muted-foreground">
              Toàn bộ phiên đăng nhập cũ đã được thu hồi. Bạn có thể đăng nhập lại bằng mật khẩu mới.
            </p>
          </div>
          <Button className="w-full" onClick={() => navigate('/login', { replace: true })}>
            <Lock className="size-4" />
            Đăng nhập ngay
          </Button>
        </div>
      )}
    </AuthLayout>
  )
}
