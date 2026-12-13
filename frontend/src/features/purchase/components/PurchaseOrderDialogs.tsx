import { useEffect } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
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
import { formatCurrency, formatDateTime, formatNumber } from '@/design-system/tokens'
import type { ProductItem } from '@/features/masterdata/api/masterdata.api'
import type { PartnerItem } from '@/features/partners/api/partners.api'
import {
  fetchPurchaseOrderHistoryApi,
  type PurchaseOrderItem,
} from '@/features/purchase/api/purchase.api'
import type { WarehouseItem } from '@/features/warehouses/api/warehouses.api'

const poSchema = z.object({
  supplierId: z.coerce.number().int().positive('Chọn nhà cung cấp'),
  warehouseId: z.coerce.number().int().positive('Chọn kho nhận'),
  orderDate: z.string().optional(),
  expectedDate: z.string().optional(),
  notes: z.string().trim().max(1000).optional(),
  items: z
    .array(
      z.object({
        productId: z.coerce.number().int().positive('Chọn sản phẩm'),
        orderedQuantity: z.coerce.number().gt(0, 'Số lượng > 0'),
        unitPrice: z.coerce.number().min(0, 'Đơn giá >= 0'),
      }),
    )
    .min(1, 'Đơn mua cần ít nhất 1 sản phẩm'),
})

export type PurchaseOrderFormValues = z.infer<typeof poSchema>

export function PurchaseOrderFormDialog({
  open,
  po,
  suppliers,
  warehouses,
  products,
  loading = false,
  onOpenChange,
  onSubmit,
}: {
  open: boolean
  po: PurchaseOrderItem | null
  suppliers: PartnerItem[]
  warehouses: WarehouseItem[]
  products: ProductItem[]
  loading?: boolean
  onOpenChange: (open: boolean) => void
  onSubmit: (values: PurchaseOrderFormValues) => Promise<void>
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
    resolver: zodResolver(poSchema),
    defaultValues: {
      supplierId: suppliers[0]?.id ?? 0,
      warehouseId: warehouses[0]?.id ?? 0,
      orderDate: new Date().toISOString().slice(0, 10),
      expectedDate: '',
      notes: '',
      items: [{ productId: products[0]?.id ?? 0, orderedQuantity: 1, unitPrice: 0 }],
    },
  })

  const { fields, append, remove } = useFieldArray({ control, name: 'items' })

  useEffect(() => {
    if (open) {
      if (po) {
        reset({
          supplierId: po.supplierId,
          warehouseId: po.warehouseId,
          orderDate: po.orderDate,
          expectedDate: po.expectedDate ?? '',
          notes: po.notes ?? '',
          items: po.items.map((i) => ({
            productId: i.productId,
            orderedQuantity: i.orderedQuantity,
            unitPrice: i.unitPrice,
          })),
        })
      } else {
        const defaultProd = products[0]
        reset({
          supplierId: suppliers[0]?.id ?? 0,
          warehouseId: warehouses[0]?.id ?? 0,
          orderDate: new Date().toISOString().slice(0, 10),
          expectedDate: '',
          notes: '',
          items: [
            {
              productId: defaultProd?.id ?? 0,
              orderedQuantity: 1,
              unitPrice: defaultProd?.purchasePrice ?? 0,
            },
          ],
        })
      }
    }
  }, [open, po, suppliers, warehouses, products, reset])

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
            {po ? `Cập nhật PO nháp: ${po.poNumber}` : 'Tạo đơn mua hàng (PO)'}
          </DialogTitle>
          <DialogDescription>
            Đơn mua ở trạng thái DRAFT có thể chỉnh sửa trước khi gửi phê duyệt.
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label>Nhà cung cấp</Label>
              <Select {...register('supplierId')}>
                <option value={0}>-- Chọn nhà cung cấp --</option>
                {suppliers.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.code} — {s.name}
                  </option>
                ))}
              </Select>
              {errors.supplierId && (
                <p className="text-xs text-destructive">{errors.supplierId.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label>Kho nhận hàng</Label>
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
              <Label>Ngày đặt hàng</Label>
              <Input type="date" {...register('orderDate')} />
            </div>
            <div className="space-y-1.5">
              <Label>Ngày dự kiến giao</Label>
              <Input type="date" {...register('expectedDate')} />
            </div>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <Label>Danh sách sản phẩm</Label>
              <Button
                type="button"
                variant="outline"
                size="xs"
                onClick={() =>
                  append({
                    productId: products[0]?.id ?? 0,
                    orderedQuantity: 1,
                    unitPrice: products[0]?.purchasePrice ?? 0,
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
                            setValue(`items.${index}.unitPrice`, found.purchasePrice)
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
                    {errors.items?.[index]?.productId && (
                      <p className="text-[11px] text-destructive">
                        {errors.items[index]?.productId?.message}
                      </p>
                    )}
                  </div>

                  <div>
                    <Input
                      type="number"
                      step="0.001"
                      min="0.001"
                      placeholder="SL"
                      {...register(`items.${index}.orderedQuantity`)}
                    />
                    {errors.items?.[index]?.orderedQuantity && (
                      <p className="text-[11px] text-destructive">
                        {errors.items[index]?.orderedQuantity?.message}
                      </p>
                    )}
                  </div>

                  <div>
                    <Input
                      type="number"
                      step="0.01"
                      min="0"
                      placeholder="Đơn giá"
                      {...register(`items.${index}.unitPrice`)}
                    />
                  </div>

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
            {errors.items?.message && (
              <p className="text-xs text-destructive">{errors.items.message}</p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label>Ghi chú</Label>
            <Textarea {...register('notes')} />
          </div>

          <div className="flex items-center justify-between rounded-lg bg-muted/40 px-3 py-2 text-sm">
            <span className="text-muted-foreground">Tổng giá trị đơn hàng:</span>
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
              {po ? 'Cập nhật PO' : 'Tạo PO nháp'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

export function PurchaseOrderDetailDialog({
  po,
  onOpenChange,
}: {
  po: PurchaseOrderItem | null
  onOpenChange: (open: boolean) => void
}) {
  const historyQuery = useQuery({
    queryKey: ['purchases', po?.id, 'history'],
    queryFn: () => fetchPurchaseOrderHistoryApi(po!.id),
    enabled: Boolean(po),
  })

  return (
    <Dialog open={Boolean(po)} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl">
        <DialogHeader>
          <div className="flex items-center gap-2.5">
            <DialogTitle>Chi tiết PO: {po?.poNumber}</DialogTitle>
            {po && <StatusBadge status={po.status} />}
          </div>
          <DialogDescription>
            NCC: {po?.supplierName} · Kho: {po?.warehouseName} · Tạo bởi {po?.createdBy}
          </DialogDescription>
        </DialogHeader>

        {po && (
          <div className="max-h-[60vh] space-y-4 overflow-y-auto pr-1 text-xs">
            {po.rejectionReason && (
              <div className="rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-destructive">
                Lý do từ chối: {po.rejectionReason}
              </div>
            )}

            <div className="overflow-hidden rounded-lg border">
              <table className="w-full text-left">
                <thead className="bg-muted/50 text-[11px] uppercase text-muted-foreground">
                  <tr>
                    <th className="px-3 py-2">Sản phẩm</th>
                    <th className="px-3 py-2 text-right">Đặt</th>
                    <th className="px-3 py-2 text-right">Đã nhập</th>
                    <th className="px-3 py-2 text-right">Còn lại</th>
                    <th className="px-3 py-2 text-right">Thành tiền</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {po.items.map((item) => (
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
                        {formatNumber(item.receivedQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums font-medium">
                        {formatNumber(item.remainingQuantity, 3)}
                      </td>
                      <td className="px-3 py-2 text-right tabular-nums font-medium">
                        {formatCurrency(item.lineTotal)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="space-y-2">
              <h4 className="font-semibold uppercase text-muted-foreground">Lịch sử phê duyệt</h4>
              {(historyQuery.data ?? []).map((h) => (
                <div
                  key={h.id}
                  className="flex items-center justify-between rounded-lg border px-3 py-2"
                >
                  <div>
                    <span className="font-semibold text-foreground">{h.action}</span>
                    <span className="ml-2 text-muted-foreground">
                      ({h.fromStatus ?? 'NEW'} → {h.toStatus})
                    </span>
                    {h.comment && <p className="text-muted-foreground">{h.comment}</p>}
                  </div>
                  <div className="text-right text-muted-foreground tabular-nums">
                    <p>{h.actorUsername}</p>
                    <p>{formatDateTime(h.actedAt)}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}
