import { apiClient } from '@/lib/axios'
import type { ApiResponse } from '@/types/api'
import type {
  AuthTokenResponse,
  ChangePasswordPayload,
  CurrentUser,
  ForgotPasswordPayload,
  ForgotPasswordResponse,
  LoginPayload,
  ResetPasswordPayload,
} from '@/types/auth'

export async function loginApi(payload: LoginPayload): Promise<AuthTokenResponse> {
  const res = await apiClient.post<ApiResponse<AuthTokenResponse>>('/auth/login', payload)
  return res.data.data
}

export async function logoutApi(refreshToken: string): Promise<void> {
  await apiClient.post('/auth/logout', { refreshToken })
}

export async function logoutAllApi(): Promise<void> {
  await apiClient.post('/auth/logout-all')
}

export async function fetchMeApi(): Promise<CurrentUser> {
  const res = await apiClient.get<ApiResponse<CurrentUser>>('/auth/me')
  return res.data.data
}

export async function forgotPasswordApi(
  payload: ForgotPasswordPayload,
): Promise<ForgotPasswordResponse> {
  const res = await apiClient.post<ApiResponse<ForgotPasswordResponse>>(
    '/auth/forgot-password',
    payload,
  )
  return res.data.data
}

export async function verifyResetTokenApi(token: string): Promise<void> {
  await apiClient.post('/auth/verify-reset-token', { token })
}

export async function resetPasswordApi(payload: ResetPasswordPayload): Promise<void> {
  await apiClient.post('/auth/reset-password', payload)
}

export async function changePasswordApi(payload: ChangePasswordPayload): Promise<void> {
  await apiClient.post('/auth/change-password', payload)
}
