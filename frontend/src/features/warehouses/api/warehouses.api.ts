import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export type WarehouseStatus = 'ACTIVE' | 'INACTIVE'

export interface WarehouseItem {
  id: number
  code: string
  name: string
  address: string | null
  managerUserId: number | null
  status: WarehouseStatus
  createdAt: string
  updatedAt: string
  version: number
}

export interface WarehouseLocationItem {
  id: number
  warehouseId: number
  code: string
  name: string
  zone: string | null
  aisle: string | null
  rack: string | null
  bin: string | null
  status: WarehouseStatus
  createdAt: string
  updatedAt: string
  version: number
}

export async function listWarehousesApi(
  params: {
    keyword?: string
    status?: WarehouseStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<WarehouseItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<WarehouseItem>>>('/warehouses', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      status: params.status || undefined,
      page: params.page,
      size: params.size,
    },
  })
  return res.data.data
}

export async function createWarehouseApi(payload: {
  code: string
  name: string
  address?: string
  managerUserId?: number
}): Promise<WarehouseItem> {
  const res = await apiClient.post<ApiResponse<WarehouseItem>>('/warehouses', payload)
  return res.data.data
}

export async function updateWarehouseApi(
  id: number,
  payload: { name: string; address?: string; managerUserId?: number },
): Promise<WarehouseItem> {
  const res = await apiClient.put<ApiResponse<WarehouseItem>>(`/warehouses/${id}`, payload)
  return res.data.data
}

export async function updateWarehouseStatusApi(
  id: number,
  status: WarehouseStatus,
): Promise<WarehouseItem> {
  const res = await apiClient.patch<ApiResponse<WarehouseItem>>(`/warehouses/${id}/status`, {
    status,
  })
  return res.data.data
}

export async function deleteWarehouseApi(id: number): Promise<void> {
  await apiClient.delete(`/warehouses/${id}`)
}

export async function listWarehouseLocationsApi(
  warehouseId: number,
): Promise<WarehouseLocationItem[]> {
  const res = await apiClient.get<ApiResponse<WarehouseLocationItem[]>>(
    `/warehouses/${warehouseId}/locations`,
  )
  return res.data.data
}

export async function createWarehouseLocationApi(
  warehouseId: number,
  payload: {
    code: string
    name: string
    zone?: string
    aisle?: string
    rack?: string
    bin?: string
  },
): Promise<WarehouseLocationItem> {
  const res = await apiClient.post<ApiResponse<WarehouseLocationItem>>(
    `/warehouses/${warehouseId}/locations`,
    payload,
  )
  return res.data.data
}

export async function deleteWarehouseLocationApi(
  warehouseId: number,
  locationId: number,
): Promise<void> {
  await apiClient.delete(`/warehouses/${warehouseId}/locations/${locationId}`)
}

export async function listWarehouseUsersApi(warehouseId: number): Promise<number[]> {
  const res = await apiClient.get<ApiResponse<number[]>>(`/warehouses/${warehouseId}/users`)
  return res.data.data
}

export async function assignWarehouseUsersApi(
  warehouseId: number,
  userIds: number[],
): Promise<void> {
  await apiClient.put(`/warehouses/${warehouseId}/users`, { userIds })
}
