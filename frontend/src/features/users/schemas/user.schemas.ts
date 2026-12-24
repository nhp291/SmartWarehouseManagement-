import { z } from 'zod'
import { passwordPolicySchema } from '@/features/auth/schemas/auth.schemas'

export const createUserSchema = z.object({
  username: z
    .string()
    .trim()
    .min(3, 'Tên đăng nhập từ 3–50 ký tự')
    .max(50, 'Tên đăng nhập tối đa 50 ký tự')
    .regex(/^[a-zA-Z0-9._-]+$/, 'Chỉ chứa chữ, số, dấu chấm, gạch dưới và gạch ngang'),
  email: z.string().trim().email('Email không hợp lệ').max(150),
  password: passwordPolicySchema,
  fullName: z.string().trim().min(1, 'Vui lòng nhập họ tên').max(150),
  phone: z.string().trim().max(30).optional(),
  roleCodes: z.array(z.string()).min(1, 'Chọn ít nhất 1 vai trò'),
})

export const updateUserSchema = z.object({
  email: z.string().trim().email('Email không hợp lệ').max(150),
  fullName: z.string().trim().min(1, 'Vui lòng nhập họ tên').max(150),
  phone: z.string().trim().max(30).optional(),
})

export const resetUserPasswordSchema = z.object({
  newPassword: passwordPolicySchema,
})

export type CreateUserFormValues = z.infer<typeof createUserSchema>
export type UpdateUserFormValues = z.infer<typeof updateUserSchema>
export type ResetUserPasswordFormValues = z.infer<typeof resetUserPasswordSchema>
