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
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import type {
  CategoryItem,
  ProductItem,
  UnitItem,
} from '@/features/masterdata/api/masterdata.api'
import {
  productSchema,
  type ProductFormValues,
} from '@/features/masterdata/schemas/masterdata.schemas'

interface ProductFormDialogProps {
  open: boolean
  product: ProductItem | null
  categories: CategoryItem[]
  units: UnitItem[]
  loading?: boolean
  onOpenChange: (open: boolean) => void
  onSubmit: (values: ProductFormValues) => Promise<void>
}

export function ProductFormDialog({
  open,
  product,
  categories,
  units,
  loading = false,
  onOpenChange,
  onSubmit,
}: ProductFormDialogProps) {
  const isEdit = Boolean(product)

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm({
    resolver: zodResolver(productSchema),
    defaultValues: {
      sku: '',
      name: '',
      description: '',
      imageUrl: '',
      categoryId: categories[0]?.id ?? 0,
      unitId: units[0]?.id ?? 0,
      purchasePrice: 0,
      sellingPrice: 0,
      minStockLevel: 0,
      trackExpiry: false,
    },
  })

  useEffect(() => {
    if (open) {
      if (product) {
        reset({
          sku: product.sku,
          name: product.name,
          description: product.description ?? '',
          imageUrl: product.imageUrl ?? '',
          categoryId: product.categoryId,
          unitId: product.unitId,
          purchasePrice: product.purchasePrice,
          sellingPrice: product.sellingPrice,
          minStockLevel: product.minStockLevel,
          trackExpiry: product.trackExpiry,
        })
      } else {
        reset({
          sku: '',
          name: '',
          description: '',
          imageUrl: '',
          categoryId: categories[0]?.id ?? 0,
          unitId: units[0]?.id ?? 0,
          purchasePrice: 0,
          sellingPrice: 0,
          minStockLevel: 0,
          trackExpiry: false,
        })
      }
    }
  }, [open, product, categories, units, reset])

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>
            {isEdit ? `Chỉnh sửa sản phẩm: ${product?.sku}` : 'Thêm sản phẩm mới'}
          </DialogTitle>
          <DialogDescription>
            {isEdit
              ? 'SKU là duy nhất và không đổi sau khi tạo.'
              : 'Nhập đầy đủ SKU (chữ in hoa), danh mục, đơn vị tính và định mức tồn kho.'}
          </DialogDescription>
        </DialogHeader>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="prod-sku">Mã SKU</Label>
              <Input
                id="prod-sku"
                disabled={isEdit}
                placeholder="SKU-LAPTOP-001"
                aria-invalid={Boolean(errors.sku)}
                {...register('sku')}
              />
              {errors.sku && (
                <p className="text-xs text-destructive">{errors.sku.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="prod-name">Tên sản phẩm</Label>
              <Input
                id="prod-name"
                placeholder="ThinkPad X1 Carbon"
                aria-invalid={Boolean(errors.name)}
                {...register('name')}
              />
              {errors.name && (
                <p className="text-xs text-destructive">{errors.name.message}</p>
              )}
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="prod-category">Danh mục</Label>
              <Select id="prod-category" {...register('categoryId')}>
                <option value={0}>-- Chọn danh mục --</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.code} — {c.name}
                  </option>
                ))}
              </Select>
              {errors.categoryId && (
                <p className="text-xs text-destructive">{errors.categoryId.message}</p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="prod-unit">Đơn vị tính</Label>
              <Select id="prod-unit" {...register('unitId')}>
                <option value={0}>-- Chọn đơn vị --</option>
                {units.map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.code} — {u.name}
                  </option>
                ))}
              </Select>
              {errors.unitId && (
                <p className="text-xs text-destructive">{errors.unitId.message}</p>
              )}
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-3">
            <div className="space-y-1.5">
              <Label htmlFor="prod-purchasePrice">Giá nhập</Label>
              <Input
                id="prod-purchasePrice"
                type="number"
                step="0.01"
                min="0"
                {...register('purchasePrice')}
              />
              {errors.purchasePrice && (
                <p className="text-xs text-destructive">{errors.purchasePrice.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="prod-sellingPrice">Giá bán</Label>
              <Input
                id="prod-sellingPrice"
                type="number"
                step="0.01"
                min="0"
                {...register('sellingPrice')}
              />
              {errors.sellingPrice && (
                <p className="text-xs text-destructive">{errors.sellingPrice.message}</p>
              )}
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="prod-minStock">Tồn tối thiểu</Label>
              <Input
                id="prod-minStock"
                type="number"
                step="0.001"
                min="0"
                {...register('minStockLevel')}
              />
              {errors.minStockLevel && (
                <p className="text-xs text-destructive">{errors.minStockLevel.message}</p>
              )}
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="prod-imageUrl">URL hình ảnh (tùy chọn)</Label>
            <Input
              id="prod-imageUrl"
              placeholder="https://..."
              {...register('imageUrl')}
            />
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="prod-description">Mô tả</Label>
            <Textarea id="prod-description" {...register('description')} />
          </div>

          <label className="flex cursor-pointer items-center gap-2 text-sm">
            <input
              type="checkbox"
              className="size-4 accent-primary"
              {...register('trackExpiry')}
            />
            <span>Theo dõi hạn sử dụng theo lô (FEFO)</span>
          </label>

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
              {isEdit ? 'Lưu thay đổi' : 'Tạo sản phẩm'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
