import { apiClient } from '@/lib/axios'
import type { LoginHistoryItem } from '@/features/users/api/users.api'
import type { ApiResponse, PageResponse } from '@/types/api'
import type { CurrentUser } from '@/types/auth'

export interface SessionItem {
  id: number
  familyId: string
  ipAddress: string | null
  userAgent: string | null
  createdAt: string
  lastUsedAt: string | null
  expiresAt: string
}

export interface UpdateProfilePayload {
  email: string
  fullName: string
  phone?: string
}

export async function updateProfileApi(payload: UpdateProfilePayload): Promise<CurrentUser> {
  const res = await apiClient.put<ApiResponse<CurrentUser>>('/auth/me', payload)
  return res.data.data
}

export async function listActiveSessionsApi(): Promise<SessionItem[]> {
  const res = await apiClient.get<ApiResponse<SessionItem[]>>('/auth/sessions')
  return res.data.data
}

export async function revokeSessionApi(sessionId: number): Promise<void> {
  await apiClient.delete(`/auth/sessions/${sessionId}`)
}

export async function fetchMyLoginHistoryApi(
  page = 0,
  size = 10,
): Promise<PageResponse<LoginHistoryItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<LoginHistoryItem>>>(
    '/auth/login-history',
    { params: { page, size } },
  )
  return res.data.data
}
