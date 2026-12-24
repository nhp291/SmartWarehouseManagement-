import { z } from 'zod'

export const uppercaseCodeSchema = z
  .string()
  .trim()
  .min(1, 'Mã không được để trống')
  .max(50, 'Tối đa 50 ký tự')
  .regex(/^[A-Z0-9_-]+$/, 'Chỉ dùng chữ IN HOA, số, gạch dưới hoặc gạch ngang')

export const productSchema = z.object({
  sku: z
    .string()
    .trim()
    .min(1, 'Vui lòng nhập mã SKU')
    .max(64)
    .regex(/^[A-Z0-9_-]+$/, 'SKU chỉ dùng chữ IN HOA, số, gạch dưới hoặc gạch ngang'),
  name: z.string().trim().min(1, 'Vui lòng nhập tên sản phẩm').max(200),
  description: z.string().trim().optional(),
  imageUrl: z.string().trim().max(500).optional(),
  categoryId: z.coerce.number().int().positive('Chọn danh mục'),
  unitId: z.coerce.number().int().positive('Chọn đơn vị tính'),
  purchasePrice: z.coerce.number().min(0, 'Giá nhập >= 0'),
  sellingPrice: z.coerce.number().min(0, 'Giá bán >= 0'),
  minStockLevel: z.coerce.number().min(0, 'Tồn tối thiểu >= 0'),
  trackExpiry: z.boolean(),
})

export const categorySchema = z.object({
  code: uppercaseCodeSchema,
  name: z.string().trim().min(1, 'Vui lòng nhập tên danh mục').max(150),
  description: z.string().trim().max(500).optional(),
})

export const unitSchema = z.object({
  code: uppercaseCodeSchema,
  name: z.string().trim().min(1, 'Vui lòng nhập tên đơn vị').max(100),
  description: z.string().trim().max(300).optional(),
})

export type ProductFormValues = z.infer<typeof productSchema>
export type CategoryFormValues = z.infer<typeof categorySchema>
export type UnitFormValues = z.infer<typeof unitSchema>
