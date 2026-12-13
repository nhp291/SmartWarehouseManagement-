import { useEffect, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Loader2, Plus, Trash2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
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
import { Textarea } from '@/components/ui/textarea'
import { uppercaseCodeSchema } from '@/features/masterdata/schemas/masterdata.schemas'
import { listUsersApi } from '@/features/users/api/users.api'
import {
  assignWarehouseUsersApi,
  createWarehouseLocationApi,
  deleteWarehouseLocationApi,
  listWarehouseLocationsApi,
  listWarehouseUsersApi,
  type WarehouseItem,
} from '@/features/warehouses/api/warehouses.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

const warehouseSchema = z.object({
  code: uppercaseCodeSchema,
  name: z.string().trim().min(1, 'Vui lòng nhập tên kho').max(150),
  address: z.string().trim().max(500).optional(),
})

const locationSchema = z.object({
  code: uppercaseCodeSchema,
  name: z.string().trim().min(1, 'Nhập tên vị trí').max(150),
  zone: z.string().trim().max(50).optional(),
  aisle: z.string().trim().max(50).optional(),
  rack: z.string().trim().max(50).optional(),
  bin: z.string().trim().max(50).optional(),
})

export type WarehouseFormValues = z.infer<typeof warehouseSchema>
type LocationFormValues = z.infer<typeof locationSchema>

interface WarehouseFormDialogProps {
  open: boolean
  warehouse: WarehouseItem | null
  loading?: boolean
  onOpenChange: (open: boolean) => void
  onSubmit: (values: WarehouseFormValues) => Promise<void>
}

export function WarehouseFormDialog({
  open,
  warehouse,
  loading = false,
  onOpenChange,
  onSubmit,
}: WarehouseFormDialogProps) {
  const isEdit = Boolean(warehouse)
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<WarehouseFormValues>({
    resolver: zodResolver(warehouseSchema),
    defaultValues: { code: '', name: '', address: '' },
  })

  useEffect(() => {
    if (open) {
      reset(
        warehouse
          ? { code: warehouse.code, name: warehouse.name, address: warehouse.address ?? '' }
          : { code: '', name: '', address: '' },
      )
    }
  }, [open, warehouse, reset])

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>
            {isEdit ? `Cập nhật kho ${warehouse?.code}` : 'Thêm kho hàng mới'}
          </DialogTitle>
          <DialogDescription>
            Mã kho viết in hoa (ví dụ: WH-HCM-01).
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="space-y-1.5">
            <Label htmlFor="wh-code">Mã kho</Label>
            <Input id="wh-code" disabled={isEdit} placeholder="WH-HCM-01" {...register('code')} />
            {errors.code && <p className="text-xs text-destructive">{errors.code.message}</p>}
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="wh-name">Tên kho</Label>
            <Input id="wh-name" placeholder="Kho tổng TP.HCM" {...register('name')} />
            {errors.name && <p className="text-xs text-destructive">{errors.name.message}</p>}
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="wh-address">Địa chỉ</Label>
            <Textarea id="wh-address" {...register('address')} />
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="size-4 animate-spin" />}
              {isEdit ? 'Lưu thay đổi' : 'Tạo kho'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

export function WarehouseLocationsDialog({
  warehouse,
  canManage,
  onOpenChange,
}: {
  warehouse: WarehouseItem | null
  canManage: boolean
  onOpenChange: (open: boolean) => void
}) {
  const queryClient = useQueryClient()
  const locationsQuery = useQuery({
    queryKey: ['warehouses', warehouse?.id, 'locations'],
    queryFn: () => listWarehouseLocationsApi(warehouse!.id),
    enabled: Boolean(warehouse),
  })

  const form = useForm<LocationFormValues>({
    resolver: zodResolver(locationSchema),
    defaultValues: { code: '', name: '', zone: '', aisle: '', rack: '', bin: '' },
  })

  const createMutation = useMutation({
    mutationFn: (values: LocationFormValues) =>
      createWarehouseLocationApi(warehouse!.id, {
        code: values.code.toUpperCase(),
        name: values.name,
        zone: values.zone || undefined,
        aisle: values.aisle || undefined,
        rack: values.rack || undefined,
        bin: values.bin || undefined,
      }),
    onSuccess: () => {
      toast.success('Đã thêm vị trí lưu trữ')
      form.reset({ code: '', name: '', zone: '', aisle: '', rack: '', bin: '' })
      void queryClient.invalidateQueries({ queryKey: ['warehouses', warehouse?.id, 'locations'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const deleteMutation = useMutation({
    mutationFn: (locationId: number) => deleteWarehouseLocationApi(warehouse!.id, locationId),
    onSuccess: () => {
      toast.success('Đã xóa vị trí lưu trữ')
      void queryClient.invalidateQueries({ queryKey: ['warehouses', warehouse?.id, 'locations'] })
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  return (
    <Dialog open={Boolean(warehouse)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>Vị trí lưu trữ: {warehouse?.name}</DialogTitle>
          <DialogDescription>
            Quản lý Zone / Aisle / Rack / Bin trong kho {warehouse?.code}.
          </DialogDescription>
        </DialogHeader>

        {canManage && (
          <form
            onSubmit={form.handleSubmit((v) => createMutation.mutate(v))}
            className="grid gap-2.5 rounded-xl border bg-muted/20 p-3 sm:grid-cols-3"
            noValidate
          >
            <Input placeholder="Mã (A-01-01)" {...form.register('code')} />
            <Input placeholder="Tên vị trí" {...form.register('name')} />
            <Input placeholder="Zone (tùy chọn)" {...form.register('zone')} />
            <Input placeholder="Aisle" {...form.register('aisle')} />
            <Input placeholder="Rack / Bin" {...form.register('rack')} />
            <Button type="submit" size="sm" disabled={createMutation.isPending}>
              {createMutation.isPending ? (
                <Loader2 className="size-4 animate-spin" />
              ) : (
                <Plus className="size-4" />
              )}
              Thêm vị trí
            </Button>
          </form>
        )}

        <div className="max-h-72 space-y-2 overflow-y-auto pr-1 text-xs">
          {locationsQuery.isLoading ? (
            <Skeleton className="h-16 w-full" />
          ) : (locationsQuery.data?.length ?? 0) === 0 ? (
            <p className="py-6 text-center text-muted-foreground">
              Kho này chưa khai báo vị trí lưu trữ nào.
            </p>
          ) : (
            locationsQuery.data?.map((loc) => (
              <div
                key={loc.id}
                className="flex items-center justify-between gap-2 rounded-lg border px-3 py-2"
              >
                <div>
                  <span className="font-mono font-semibold text-foreground">{loc.code}</span>
                  <span className="ml-2 font-medium">{loc.name}</span>
                  <p className="text-[11px] text-muted-foreground">
                    {[loc.zone && `Zone ${loc.zone}`, loc.aisle && `Aisle ${loc.aisle}`, loc.rack && `Rack ${loc.rack}`, loc.bin && `Bin ${loc.bin}`]
                      .filter(Boolean)
                      .join(' · ') || 'Không có phân khu chi tiết'}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <StatusBadge status={loc.status} />
                  {canManage && (
                    <Button
                      variant="ghost"
                      size="icon-xs"
                      aria-label={`Xóa vị trí ${loc.code}`}
                      disabled={deleteMutation.isPending}
                      onClick={() => deleteMutation.mutate(loc.id)}
                    >
                      <Trash2 className="size-3.5 text-destructive" />
                    </Button>
                  )}
                </div>
              </div>
            ))
          )}
        </div>
      </DialogContent>
    </Dialog>
  )
}

export function WarehouseScopeDialog({
  warehouse,
  onOpenChange,
}: {
  warehouse: WarehouseItem | null
  onOpenChange: (open: boolean) => void
}) {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canReadUsers = hasPermission(PERMISSIONS.USER_READ)

  const [selectedUserIds, setSelectedUserIds] = useState<number[]>([])

  const assignedQuery = useQuery({
    queryKey: ['warehouses', warehouse?.id, 'users'],
    queryFn: () => listWarehouseUsersApi(warehouse!.id),
    enabled: Boolean(warehouse),
  })

  const usersQuery = useQuery({
    queryKey: ['users', 'scope-picker'],
    queryFn: () => listUsersApi({ page: 0, size: 100 }),
    enabled: Boolean(warehouse) && canReadUsers,
  })

  useEffect(() => {
    if (assignedQuery.data) {
      setSelectedUserIds(assignedQuery.data)
    }
  }, [assignedQuery.data])

  const saveMutation = useMutation({
    mutationFn: () => assignWarehouseUsersApi(warehouse!.id, selectedUserIds),
    onSuccess: () => {
      toast.success(`Đã cập nhật phạm vi nhân viên cho kho ${warehouse?.code}`)
      void queryClient.invalidateQueries({ queryKey: ['warehouses', warehouse?.id, 'users'] })
      onOpenChange(false)
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const toggleUser = (id: number) => {
    setSelectedUserIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id],
    )
  }

  return (
    <Dialog open={Boolean(warehouse)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>Phân quyền phạm vi kho: {warehouse?.code}</DialogTitle>
          <DialogDescription>
            Nhân viên được gán sẽ có quyền thao tác trong kho này (ADMIN và MANAGER mặc định có quyền toàn cục).
          </DialogDescription>
        </DialogHeader>

        {assignedQuery.isLoading || usersQuery.isLoading ? (
          <Skeleton className="h-32 w-full" />
        ) : !canReadUsers ? (
          <p className="text-sm text-muted-foreground">
            Bạn cần quyền `USER_READ` để chọn danh sách nhân viên. Các user ID hiện tại:{' '}
            {selectedUserIds.join(', ') || 'Chưa có'}.
          </p>
        ) : (
          <div className="max-h-72 space-y-1.5 overflow-y-auto rounded-lg border p-3">
            {(usersQuery.data?.items ?? []).map((u) => (
              <label
                key={u.id}
                className="flex cursor-pointer items-center justify-between gap-2 rounded-md px-2 py-1.5 text-xs hover:bg-muted/50"
              >
                <div className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    checked={selectedUserIds.includes(u.id)}
                    onChange={() => toggleUser(u.id)}
                    className="size-4 accent-primary"
                  />
                  <span className="font-medium text-foreground">{u.fullName}</span>
                  <span className="font-mono text-muted-foreground">@{u.username}</span>
                </div>
                <span className="text-[11px] text-muted-foreground">{u.roles.join(', ')}</span>
              </label>
            ))}
          </div>
        )}

        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Hủy
          </Button>
          <Button
            disabled={saveMutation.isPending || !canReadUsers}
            onClick={() => saveMutation.mutate()}
          >
            {saveMutation.isPending && <Loader2 className="size-4 animate-spin" />}
            Lưu phạm vi kho
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
