import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'
import type { UserStatus } from '@/types/auth'

export interface UserItem {
  id: number
  username: string
  email: string
  fullName: string
  phone: string | null
  status: UserStatus
  roles: string[]
  createdAt: string
  updatedAt: string
  version: number
}

export interface LoginHistoryItem {
  id: number
  eventType: string
  status: string
  detail: string
  ipAddress: string | null
  traceId: string | null
  createdAt: string
}

export interface ListUsersParams {
  keyword?: string
  status?: UserStatus | ''
  roleCode?: string
  page: number
  size: number
  sort?: string
}

export interface CreateUserPayload {
  username: string
  email: string
  password: string
  fullName: string
  phone?: string
  roleCodes: string[]
}

export interface UpdateUserPayload {
  email: string
  fullName: string
  phone?: string
}

export async function listUsersApi(
  params: ListUsersParams,
  signal?: AbortSignal,
): Promise<PageResponse<UserItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<UserItem>>>('/users', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      status: params.status || undefined,
      roleCode: params.roleCode || undefined,
      page: params.page,
      size: params.size,
      sort: params.sort,
    },
  })
  return res.data.data
}

export async function createUserApi(payload: CreateUserPayload): Promise<UserItem> {
  const res = await apiClient.post<ApiResponse<UserItem>>('/users', payload)
  return res.data.data
}

export async function updateUserApi(id: number, payload: UpdateUserPayload): Promise<UserItem> {
  const res = await apiClient.put<ApiResponse<UserItem>>(`/users/${id}`, payload)
  return res.data.data
}

export async function updateUserStatusApi(id: number, status: UserStatus): Promise<UserItem> {
  const res = await apiClient.patch<ApiResponse<UserItem>>(`/users/${id}/status`, { status })
  return res.data.data
}

export async function assignUserRolesApi(id: number, roleCodes: string[]): Promise<UserItem> {
  const res = await apiClient.put<ApiResponse<UserItem>>(`/users/${id}/roles`, { roleCodes })
  return res.data.data
}

export async function resetUserPasswordApi(id: number, newPassword: string): Promise<void> {
  await apiClient.post(`/users/${id}/reset-password`, { newPassword })
}

export async function fetchUserLoginHistoryApi(
  id: number,
  page = 0,
  size = 15,
): Promise<PageResponse<LoginHistoryItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<LoginHistoryItem>>>(
    `/users/${id}/login-history`,
    { params: { page, size } },
  )
  return res.data.data
}
