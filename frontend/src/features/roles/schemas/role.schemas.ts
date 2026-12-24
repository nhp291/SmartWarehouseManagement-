import { z } from 'zod'

export const createRoleSchema = z.object({
  code: z
    .string()
    .trim()
    .min(2, 'Mã vai trò từ 2–50 ký tự')
    .max(50, 'Mã vai trò tối đa 50 ký tự')
    .regex(/^[A-Z][A-Z0-9_]*$/, 'Chỉ gồm chữ in hoa, số và dấu gạch dưới, bắt đầu bằng chữ cái'),
  name: z.string().trim().min(1, 'Vui lòng nhập tên vai trò').max(100),
  description: z.string().trim().max(255).optional(),
  permissionCodes: z.array(z.string()),
})

export const updateRoleSchema = z.object({
  name: z.string().trim().min(1, 'Vui lòng nhập tên vai trò').max(100),
  description: z.string().trim().max(255).optional(),
})

export type CreateRoleFormValues = z.infer<typeof createRoleSchema>
export type UpdateRoleFormValues = z.infer<typeof updateRoleSchema>
