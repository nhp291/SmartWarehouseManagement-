import { useEffect } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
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
import type { UserItem } from '@/features/users/api/users.api'
import {
  createUserSchema,
  updateUserSchema,
  type CreateUserFormValues,
  type UpdateUserFormValues,
} from '@/features/users/schemas/user.schemas'
import { SYSTEM_ROLES } from '@/types/auth'

interface CreateUserDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  availableRoles?: string[]
  loading?: boolean
  onSubmit: (values: CreateUserFormValues) => Promise<void>
}

export function CreateUserDialog({
  open,
  onOpenChange,
  availableRoles,
  loading = false,
  onSubmit,
}: CreateUserDialogProps) {
  const roleOptions = availableRoles && availableRoles.length > 0
    ? availableRoles
    : [...SYSTEM_ROLES]

  const {
    register,
    handleSubmit,
    watch,
    setValue,
    reset,
    formState: { errors },
  } = useForm<CreateUserFormValues>({
    resolver: zodResolver(createUserSchema),
    defaultValues: {
      username: '',
      email: '',
      password: '',
      fullName: '',
      phone: '',
      roleCodes: ['WAREHOUSE_STAFF'],
    },
  })

  useEffect(() => {
    if (open) {
      reset({
        username: '',
        email: '',
        password: '',
        fullName: '',
        phone: '',
        roleCodes: ['WAREHOUSE_STAFF'],
      })
    }
  }, [open, reset])

  const selectedRoles = watch('roleCodes')

  const toggleRole = (code: string) => {
    const next = selectedRoles.includes(code)
      ? selectedRoles.filter((r) => r !== code)
      : [...selectedRoles, code]
    setValue('roleCodes', next, { shouldValidate: true })
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>Tạo tài khoản mới</DialogTitle>
          <DialogDescription>
            Tài khoản nội bộ tuân thủ chính sách mật khẩu mạnh và phân quyền RBAC.
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="create-username">Tên đăng nhập</Label>
              <Input
                id="create-username"
                placeholder="wh_staff01"
                aria-invalid={Boolean(errors.username)}
                {...register('username')}
              />
              {errors.username && (
                <p className="text-xs text-destructive">{errors.username.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="create-email">Email</Label>
              <Input
                id="create-email"
                type="email"
                placeholder="staff01@iscms.local"
                aria-invalid={Boolean(errors.email)}
                {...register('email')}
              />
              {errors.email && (
                <p className="text-xs text-destructive">{errors.email.message}</p>
              )}
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="create-fullName">Họ và tên</Label>
              <Input
                id="create-fullName"
                placeholder="Nguyễn Văn A"
                aria-invalid={Boolean(errors.fullName)}
                {...register('fullName')}
              />
              {errors.fullName && (
                <p className="text-xs text-destructive">{errors.fullName.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="create-phone">Số điện thoại</Label>
              <Input
                id="create-phone"
                placeholder="0901234567"
                {...register('phone')}
              />
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="create-password">Mật khẩu khởi tạo</Label>
            <Input
              id="create-password"
              type="password"
              placeholder="Tối thiểu 8 ký tự, gồm hoa, thường, số"
              aria-invalid={Boolean(errors.password)}
              {...register('password')}
            />
            {errors.password && (
              <p className="text-xs text-destructive">{errors.password.message}</p>
            )}
          </div>

          <div className="space-y-2">
            <Label>Vai trò được gán</Label>
            <div className="grid grid-cols-2 gap-2 rounded-lg border p-3 sm:grid-cols-3">
              {roleOptions.map((code) => (
                <label
                  key={code}
                  className="flex cursor-pointer items-center gap-2 text-xs font-medium"
                >
                  <input
                    type="checkbox"
                    checked={selectedRoles.includes(code)}
                    onChange={() => toggleRole(code)}
                    className="size-4 rounded border-input accent-primary"
                  />
                  <span className="truncate">{code}</span>
                </label>
              ))}
            </div>
            {errors.roleCodes && (
              <p className="text-xs text-destructive">{errors.roleCodes.message}</p>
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
              Tạo tài khoản
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

interface EditUserDialogProps {
  user: UserItem | null
  onOpenChange: (open: boolean) => void
  loading?: boolean
  onSubmit: (id: number, values: UpdateUserFormValues) => Promise<void>
}

export function EditUserDialog({
  user,
  onOpenChange,
  loading = false,
  onSubmit,
}: EditUserDialogProps) {
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<UpdateUserFormValues>({
    resolver: zodResolver(updateUserSchema),
    defaultValues: { email: '', fullName: '', phone: '' },
  })

  useEffect(() => {
    if (user) {
      reset({
        email: user.email,
        fullName: user.fullName,
        phone: user.phone ?? '',
      })
    }
  }, [user, reset])

  return (
    <Dialog open={Boolean(user)} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Cập nhật thông tin: {user?.username}</DialogTitle>
          <DialogDescription>
            Chỉnh sửa email, họ tên và số điện thoại liên hệ của người dùng.
          </DialogDescription>
        </DialogHeader>

        <form
          onSubmit={handleSubmit(async (values) => {
            if (user) await onSubmit(user.id, values)
          })}
          className="space-y-4"
          noValidate
        >
          <div className="space-y-1.5">
            <Label htmlFor="edit-email">Email</Label>
            <Input
              id="edit-email"
              type="email"
              aria-invalid={Boolean(errors.email)}
              {...register('email')}
            />
            {errors.email && (
              <p className="text-xs text-destructive">{errors.email.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="edit-fullName">Họ và tên</Label>
            <Input
              id="edit-fullName"
              aria-invalid={Boolean(errors.fullName)}
              {...register('fullName')}
            />
            {errors.fullName && (
              <p className="text-xs text-destructive">{errors.fullName.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="edit-phone">Số điện thoại</Label>
            <Input id="edit-phone" {...register('phone')} />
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
              Lưu thay đổi
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
