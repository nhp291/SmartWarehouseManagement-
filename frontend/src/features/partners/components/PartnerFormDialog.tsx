import { useEffect } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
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
import { uppercaseCodeSchema } from '@/features/masterdata/schemas/masterdata.schemas'
import type { PartnerItem } from '@/features/partners/api/partners.api'

const partnerSchema = z.object({
  code: uppercaseCodeSchema,
  name: z.string().trim().min(1, 'Vui lòng nhập tên đối tác').max(200),
  contactName: z.string().trim().max(150).optional(),
  phone: z.string().trim().max(30).optional(),
  email: z
    .string()
    .trim()
    .max(150)
    .refine((val) => val === '' || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(val), 'Email không hợp lệ')
    .optional(),
  address: z.string().trim().max(500).optional(),
})

export type PartnerFormValues = z.infer<typeof partnerSchema>

interface PartnerFormDialogProps {
  open: boolean
  entityLabel: string
  codeExample: string
  partner: PartnerItem | null
  loading?: boolean
  onOpenChange: (open: boolean) => void
  onSubmit: (values: PartnerFormValues) => Promise<void>
}

export function PartnerFormDialog({
  open,
  entityLabel,
  codeExample,
  partner,
  loading = false,
  onOpenChange,
  onSubmit,
}: PartnerFormDialogProps) {
  const isEdit = Boolean(partner)

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<PartnerFormValues>({
    resolver: zodResolver(partnerSchema),
    defaultValues: {
      code: '',
      name: '',
      contactName: '',
      phone: '',
      email: '',
      address: '',
    },
  })

  useEffect(() => {
    if (open) {
      reset(
        partner
          ? {
              code: partner.code,
              name: partner.name,
              contactName: partner.contactName ?? '',
              phone: partner.phone ?? '',
              email: partner.email ?? '',
              address: partner.address ?? '',
            }
          : {
              code: '',
              name: '',
              contactName: '',
              phone: '',
              email: '',
              address: '',
            },
      )
    }
  }, [open, partner, reset])

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>
            {isEdit ? `Chỉnh sửa ${entityLabel}: ${partner?.code}` : `Thêm ${entityLabel} mới`}
          </DialogTitle>
          <DialogDescription>
            {isEdit
              ? 'Cập nhật thông tin liên hệ và địa chỉ.'
              : `Nhập mã viết in hoa (ví dụ: ${codeExample}) và thông tin liên hệ.`}
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="partner-code">Mã {entityLabel}</Label>
              <Input
                id="partner-code"
                disabled={isEdit}
                placeholder={codeExample}
                {...register('code')}
              />
              {errors.code && (
                <p className="text-xs text-destructive">{errors.code.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="partner-name">Tên {entityLabel}</Label>
              <Input id="partner-name" {...register('name')} />
              {errors.name && (
                <p className="text-xs text-destructive">{errors.name.message}</p>
              )}
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="partner-contact">Người liên hệ</Label>
              <Input id="partner-contact" {...register('contactName')} />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="partner-phone">Số điện thoại</Label>
              <Input id="partner-phone" {...register('phone')} />
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="partner-email">Email</Label>
            <Input id="partner-email" type="email" {...register('email')} />
            {errors.email && (
              <p className="text-xs text-destructive">{errors.email.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="partner-address">Địa chỉ</Label>
            <Textarea id="partner-address" {...register('address')} />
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
              {isEdit ? 'Lưu thay đổi' : 'Tạo mới'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
