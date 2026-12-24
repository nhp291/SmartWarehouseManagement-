import { useEffect } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { Loader2, Plus, Trash2 } from 'lucide-react'
import { useFieldArray, useForm } from 'react-hook-form'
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
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { formatCurrency, formatNumber } from '@/design-system/tokens'
import type { ProductItem } from '@/features/masterdata/api/masterdata.api'
import type { PartnerItem } from '@/features/partners/api/partners.api'
import type { SalesOrderItem } from '@/features/sales/api/sales.api'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'

const soSchema = z.object({
  customerId: z.coerce.number().int().positive('Chọn khách hàng'),
  warehouseId: z.coerce.number().int().positive('Chọn kho xuất'),
  orderDate: z.string().optional(),
  requestedDeliveryDate: z.string().optional(),
  notes: z.string().trim().max(1000).optional(),
  items: z
    .array(
      z.object({
        productId: z.coerce.number().int().positive('Chọn sản phẩm'),
        orderedQuantity: z.coerce.number().gt(0, 'Số lượng > 0'),
        unitPrice: z.coerce.number().min(0, 'Đơn giá >= 0'),
      }),
    )
    .min(1, 'Đơn bán cần ít nhất 1 sản phẩm'),
})

export type SalesOrderFormValues = z.infer<typeof soSchema>

export function SalesOrderFormDialog({
  open,
  so,
  customers,
  warehouses,
  products,
  loading = false,
  onOpenChange,
  onSubmit,
}: {
  open: boolean
  so: SalesOrderItem | null
  customers: PartnerItem[]
  warehouses: WarehouseItem[]
  products: ProductItem[]
  loading?: boolean
  onOpenChange: (open: boolean) => void
  onSubmit: (values: SalesOrderFormValues) => Promise<void>
}) {
  const {
    register,
    control,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors },
  } = useForm({
    resolver: zodResolver(soSchema),
    defaultValues: {
      customerId: customers[0]?.id ?? 0,
      warehouseId: warehouses[0]?.id ?? 0,
      orderDate: new Date().toISOString().slice(0, 10),
      requestedDeliveryDate: '',
      notes: '',
      items: [{ productId: products[0]?.id ?? 0, orderedQuantity: 1, unitPrice: 0 }],
    },
  })

  const { fields, append, remove } = useFieldArray({ control, name: 'items' })

  useEffect(() => {
    if (open) {
      if (so) {
        reset({
          customerId: so.customerId,
          warehouseId: so.warehouseId,
          orderDate: so.orderDate,
          requestedDeliveryDate: so.requestedDeliveryDate ?? '',
          notes: so.notes ?? '',
          items: so.items.map((i) => ({
            productId: i.productId,
            orderedQuantity: i.orderedQuantity,
            unitPrice: i.unitPrice,
          })),
        })
      } else {
        const defaultProd = products[0]
        reset({
          customerId: customers[0]?.id ?? 0,
          warehouseId: warehouses[0]?.id ?? 0,
          orderDate: new Date().toISOString().slice(0, 10),
          requestedDeliveryDate: '',
          notes: '',
          items: [
            {
              productId: defaultProd?.id ?? 0,
              orderedQuantity: 1,
              unitPrice: defaultProd?.sellingPrice ?? 0,
            },
          ],
        })
      }
    }
  }, [open, so, customers, warehouses, products, reset])

  const watchedItems = watch('items')
  const totalAmount = (watchedItems ?? []).reduce(
    (sum, item) => sum + Number(item.orderedQuantity || 0) * Number(item.unitPrice || 0),
    0,
  )

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl">
        <DialogHeader>
          <DialogTitle>
            {so ? `Cập nhật SO nháp: ${so.soNumber}` : 'Tạo đơn bán hàng (SO)'}
          </DialogTitle>
          <DialogDescription>
            Khi gửi duyệt sẽ kiểm tra tồn kho khả dụng, và khi duyệt sẽ giữ chỗ tồn kho tự động.
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label>Khách hàng</Label>
              <Select {...register('customerId')}>
                <option value={0}>-- Chọn khách hàng --</option>
                {customers.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.code} — {c.name}
                  </option>
                ))}
              </Select>
              {errors.customerId && (
                <p className="text-xs text-destructive">{errors.customerId.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label>Kho xuất hàng</Label>
              <Select {...register('warehouseId')}>
                <option value={0}>-- Chọn kho --</option>
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.code} — {w.name}
                  </option>
                ))}
              </Select>
              {errors.warehouseId && (
                <p className="text-xs text-destructive">{errors.warehouseId.message}</p>
              )}
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label>Ngày đơn hàng</Label>
              <Input type="date" {...register('orderDate')} />
            </div>
            <div className="space-y-1.5">
              <Label>Ngày yêu cầu giao</Label>
              <Input type="date" {...register('requestedDeliveryDate')} />
            </div>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <Label>Sản phẩm đặt bán</Label>
              <Button
                type="button"
                variant="outline"
                size="xs"
                onClick={() =>
                  append({
                    productId: products[0]?.id ?? 0,
                    orderedQuantity: 1,
                    unitPrice: products[0]?.sellingPrice ?? 0,
                  })
                }
              >
                <Plus className="size-3.5" />
                Thêm dòng
              </Button>
            </div>

            <div className="max-h-56 space-y-2 overflow-y-auto rounded-lg border p-2.5">
              {fields.map((field, index) => (
                <div
                  key={field.id}
                  className="grid items-start gap-2 sm:grid-cols-[1fr_110px_130px_36px]"
                >
                  <div>
                    <Select
                      {...register(`items.${index}.productId`, {
                        onChange: (e) => {
                          const found = products.find((p) => p.id === Number(e.target.value))
                          if (found) {
                            setValue(`items.${index}.unitPrice`, found.sellingPrice)
                          }
                        },
                      })}
                    >
                      <option value={0}>-- Sản phẩm --</option>
                      {products.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.sku} — {p.name}
                        </option>
                      ))}
                    </Select>
                  </div>
                  <Input
                    type="number"
                    step="0.001"
                    min="0.001"
                    {...register(`items.${index}.orderedQuantity`)}
                  />
                  <Input
                    type="number"
                    step="0.01"
                    min="0"
                    {...register(`items.${index}.unitPrice`)}
                  />
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    disabled={fields.length <= 1}
                    onClick={() => remove(index)}
                  >
                    <Trash2 className="size-3.5 text-destructive" />
                  </Button>
                </div>
              ))}
            </div>
          </div>

          <div className="space-y-1.5">
            <Label>Ghi chú</Label>
            <Textarea {...register('notes')} />
          </div>

          <div className="flex items-center justify-between rounded-lg bg-muted/40 px-3 py-2 text-sm">
            <span className="text-muted-foreground">Tổng giá trị đơn bán:</span>
            <span className="font-semibold text-foreground tabular-nums">
              {formatCurrency(totalAmount)}
            </span>
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={loading}>
              {loading && <Loader2 className="size-4 animate-spin" />}
              {so ? 'Cập nhật SO' : 'Tạo SO nháp'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

export function SalesOrderDetailDialog({
  so,
  onOpenChange,
}: {
  so: SalesOrderItem | null
  onOpenChange: (open: boolean) => void
}) {
  return (
    <Dialog open={Boolean(so)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl">
        <DialogHeader>
          <div className="flex items-center gap-2.5">
            <DialogTitle>Chi tiết SO: {so?.soNumber}</DialogTitle>
            {so && <StatusBadge status={so.status} />}
          </div>
          <DialogDescription>
            Khách hàng: {so?.customerName} · Kho xuất: {so?.warehouseName} · Tạo bởi {so?.createdBy}
          </DialogDescription>
        </DialogHeader>

        {so && (
          <div className="space-y-3 text-xs">
            {so.rejectionReason && (
              <div className="rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-destructive">
                Lý do từ chối: {so.rejectionReason}
              </div>
            )}
            <div className="overflow-hidden rounded-lg border">
              <table className="w-full text-left">
                <thead className="bg-muted/50 text-[11px] uppercase text-muted-foreground">
                  <tr>
                    <th className="px-3 py-2">Sản phẩm</th>
                    <th className="px-3 py-2 text-right">Đặt</th>
                    <th className="px-3 py-2 text-right">Đã xuất</th>
                    <th className="px-3 py-2 text-right">Còn lại</th>
                    <th className="px-3 py-2 text-right">Thành tiền</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {so.items.map((item) => (
                    <tr key={item.id}>
                      <td className="px-3 py-2">
                        <p className="font-medium text-foreground">{item.productName}</p>
                        <p className="font-mono text-[11px] text-muted-foreground">
                          {item.productSku}
                        </p>
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums">
                        {formatNumber(item.orderedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums text-success">
                        {formatNumber(item.issuedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right font-medium tabular-nums">
                        {formatNumber(item.remainingQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right font-medium tabular-nums">
                        {formatCurrency(item.lineTotal)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}
