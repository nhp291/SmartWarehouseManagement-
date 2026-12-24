import { apiClient } from '@/lib/axios'
import type { ApiResponse } from '@/types/api'

export interface RoleItem {
  id: number
  code: string
  name: string
  description: string | null
  system: boolean
  permissions: string[]
  createdAt: string
  updatedAt: string
  version: number
}

export interface PermissionItem {
  id: number
  code: string
  resource: string
  action: string
  description: string
}

export interface PermissionGroup {
  resource: string
  permissions: PermissionItem[]
}

export interface CreateRolePayload {
  code: string
  name: string
  description?: string
  permissionCodes: string[]
}

export interface UpdateRolePayload {
  name: string
  description?: string
}

export async function listRolesApi(): Promise<RoleItem[]> {
  const res = await apiClient.get<ApiResponse<RoleItem[]>>('/roles')
  return res.data.data
}

export async function listPermissionsGroupedApi(): Promise<PermissionGroup[]> {
  const res = await apiClient.get<ApiResponse<PermissionGroup[]>>('/permissions')
  return res.data.data
}

export async function createRoleApi(payload: CreateRolePayload): Promise<RoleItem> {
  const res = await apiClient.post<ApiResponse<RoleItem>>('/roles', payload)
  return res.data.data
}

export async function updateRoleApi(id: number, payload: UpdateRolePayload): Promise<RoleItem> {
  const res = await apiClient.put<ApiResponse<RoleItem>>(`/roles/${id}`, payload)
  return res.data.data
}

export async function deleteRoleApi(id: number): Promise<void> {
  await apiClient.delete(`/roles/${id}`)
}

export async function assignRolePermissionsApi(
  id: number,
  permissionCodes: string[],
): Promise<RoleItem> {
  const res = await apiClient.put<ApiResponse<RoleItem>>(`/roles/${id}/permissions`, {
    permissionCodes,
  })
  return res.data.data
}
