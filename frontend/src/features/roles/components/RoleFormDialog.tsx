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
import { Textarea } from '@/components/ui/textarea'
import type { PermissionGroup, RoleItem } from '@/features/roles/api/roles.api'
import {
  createRoleSchema,
  updateRoleSchema,
  type CreateRoleFormValues,
  type UpdateRoleFormValues,
} from '@/features/roles/schemas/role.schemas'

interface CreateRoleDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  permissionGroups: PermissionGroup[]
  loading?: boolean
  onSubmit: (values: CreateRoleFormValues) => Promise<void>
}

export function CreateRoleDialog({
  open,
  onOpenChange,
  permissionGroups,
  loading = false,
  onSubmit,
}: CreateRoleDialogProps) {
  const {
    register,
    handleSubmit,
    watch,
    setValue,
    reset,
    formState: { errors },
  } = useForm<CreateRoleFormValues>({
    resolver: zodResolver(createRoleSchema),
    defaultValues: { code: '', name: '', description: '', permissionCodes: [] },
  })

  useEffect(() => {
    if (open) {
      reset({ code: '', name: '', description: '', permissionCodes: [] })
    }
  }, [open, reset])

  const selected = watch('permissionCodes')

  const togglePermission = (code: string) => {
    const next = selected.includes(code)
      ? selected.filter((c) => c !== code)
      : [...selected, code]
    setValue('permissionCodes', next)
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>Tạo vai trò tùy chỉnh</DialogTitle>
          <DialogDescription>
            Tạo role mới theo chuẩn mã in hoa (ví dụ: INVENTORY_AUDITOR) và gán các quyền phù hợp.
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="role-code">Mã vai trò</Label>
              <Input
                id="role-code"
                placeholder="INVENTORY_AUDITOR"
                aria-invalid={Boolean(errors.code)}
                {...register('code')}
              />
              {errors.code && (
                <p className="text-xs text-destructive">{errors.code.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="role-name">Tên vai trò</Label>
              <Input
                id="role-name"
                placeholder="Inventory Auditor"
                aria-invalid={Boolean(errors.name)}
                {...register('name')}
              />
              {errors.name && (
                <p className="text-xs text-destructive">{errors.name.message}</p>
              )}
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="role-desc">Mô tả</Label>
            <Textarea
              id="role-desc"
              placeholder="Mô tả phạm vi trách nhiệm..."
              {...register('description')}
            />
          </div>

          {permissionGroups.length > 0 && (
            <div className="space-y-1.5">
              <Label>Quyền gán ban đầu ({selected.length} đã chọn)</Label>
              <div className="max-h-56 space-y-3 overflow-y-auto rounded-lg border p-3">
                {permissionGroups.map((group) => (
                  <div key={group.resource} className="space-y-1.5">
                    <p className="text-xs font-semibold text-muted-foreground uppercase">
                      {group.resource}
                    </p>
                    <div className="grid gap-1.5 sm:grid-cols-2">
                      {group.permissions.map((perm) => (
                        <label
                          key={perm.code}
                          className="flex cursor-pointer items-center gap-2 text-xs"
                        >
                          <input
                            type="checkbox"
                            checked={selected.includes(perm.code)}
                            onChange={() => togglePermission(perm.code)}
                            className="size-3.5 accent-primary"
                          />
                          <span className="font-mono">{perm.code}</span>
                        </label>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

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
              Tạo vai trò
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

interface EditRoleDialogProps {
  role: RoleItem | null
  onOpenChange: (open: boolean) => void
  loading?: boolean
  onSubmit: (id: number, values: UpdateRoleFormValues) => Promise<void>
}

export function EditRoleDialog({
  role,
  onOpenChange,
  loading = false,
  onSubmit,
}: EditRoleDialogProps) {
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<UpdateRoleFormValues>({
    resolver: zodResolver(updateRoleSchema),
    defaultValues: { name: '', description: '' },
  })

  useEffect(() => {
    if (role) {
      reset({ name: role.name, description: role.description ?? '' })
    }
  }, [role, reset])

  return (
    <Dialog open={Boolean(role)} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Chỉnh sửa vai trò: {role?.code}</DialogTitle>
          <DialogDescription>
            Mã vai trò là cố định; bạn có thể cập nhật tên hiển thị và mô tả.
          </DialogDescription>
        </DialogHeader>

        <form
          onSubmit={handleSubmit(async (values) => {
            if (role) await onSubmit(role.id, values)
          })}
          className="space-y-4"
          noValidate
        >
          <div className="space-y-1.5">
            <Label htmlFor="edit-role-name">Tên vai trò</Label>
            <Input
              id="edit-role-name"
              aria-invalid={Boolean(errors.name)}
              {...register('name')}
            />
            {errors.name && (
              <p className="text-xs text-destructive">{errors.name.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="edit-role-desc">Mô tả</Label>
            <Textarea id="edit-role-desc" {...register('description')} />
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
