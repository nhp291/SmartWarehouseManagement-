export type UserStatus = 'ACTIVE' | 'INACTIVE' | 'LOCKED'

export const SYSTEM_ROLES = [
  'ADMIN',
  'MANAGER',
  'WAREHOUSE_MANAGER',
  'WAREHOUSE_STAFF',
  'PURCHASING_STAFF',
  'SALES_STAFF',
  'INVENTORY_CLERK',
] as const

export type SystemRoleCode = (typeof SYSTEM_ROLES)[number]

export interface CurrentUser {
  id: number
  username: string
  email: string
  fullName: string
  phone: string | null
  status: UserStatus
  roles: string[]
  permissions: string[]
}

export interface AuthTokenResponse {
  tokenType: string
  accessToken: string
  expiresInSeconds: number
  refreshToken: string
  user: CurrentUser
}

export interface LoginPayload {
  identifier: string
  password: string
}

export interface ForgotPasswordPayload {
  email: string
}

export interface ForgotPasswordResponse {
  message: string
  resetToken: string | null
}

export interface ResetPasswordPayload {
  token: string
  newPassword: string
}

export interface ChangePasswordPayload {
  currentPassword: string
  newPassword: string
}
