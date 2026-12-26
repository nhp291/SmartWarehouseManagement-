import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export type RecordStatus = 'ACTIVE' | 'INACTIVE'

export interface ProductItem {
  id: number
  sku: string
  name: string
  description: string | null
  imageUrl: string | null
  categoryId: number
  categoryName: string | null
  unitId: number
  unitCode: string | null
  purchasePrice: number
  sellingPrice: number
  minStockLevel: number
  trackExpiry: boolean
  status: RecordStatus
  createdAt: string
  updatedAt: string
  version: number
}

export interface CategoryItem {
  id: number
  code: string
  name: string
  description: string | null
  status: RecordStatus
  createdAt: string
  updatedAt: string
  version: number
}

export interface UnitItem {
  id: number
  code: string
  name: string
  description: string | null
  createdAt: string
  updatedAt: string
  version: number
}

export interface CreateProductPayload {
  sku: string
  name: string
  description?: string
  imageUrl?: string
  categoryId: number
  unitId: number
  purchasePrice: number
  sellingPrice: number
  minStockLevel: number
  trackExpiry: boolean
}

export type UpdateProductPayload = Omit<CreateProductPayload, 'sku'>

export async function listProductsApi(
  params: {
    keyword?: string
    categoryId?: number
    status?: RecordStatus | ''
    page: number
    size: number
    sort?: string
  },
  signal?: AbortSignal,
): Promise<PageResponse<ProductItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<ProductItem>>>('/products', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      categoryId: params.categoryId || undefined,
      status: params.status || undefined,
      page: params.page,
      size: params.size,
      sort: params.sort,
    },
  })
  return res.data.data
}

export async function createProductApi(payload: CreateProductPayload): Promise<ProductItem> {
  const res = await apiClient.post<ApiResponse<ProductItem>>('/products', payload)
  return res.data.data
}

export async function updateProductApi(
  id: number,
  payload: UpdateProductPayload,
): Promise<ProductItem> {
  const res = await apiClient.put<ApiResponse<ProductItem>>(`/products/${id}`, payload)
  return res.data.data
}

export async function updateProductStatusApi(
  id: number,
  status: RecordStatus,
): Promise<ProductItem> {
  const res = await apiClient.patch<ApiResponse<ProductItem>>(`/products/${id}/status`, {
    status,
  })
  return res.data.data
}

export async function deleteProductApi(id: number): Promise<void> {
  await apiClient.delete(`/products/${id}`)
}

export async function listCategoriesApi(
  params: {
    keyword?: string
    status?: RecordStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<CategoryItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<CategoryItem>>>('/categories', {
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

export async function createCategoryApi(payload: {
  code: string
  name: string
  description?: string
}): Promise<CategoryItem> {
  const res = await apiClient.post<ApiResponse<CategoryItem>>('/categories', payload)
  return res.data.data
}

export async function updateCategoryApi(
  id: number,
  payload: { name: string; description?: string; status?: RecordStatus },
): Promise<CategoryItem> {
  const res = await apiClient.put<ApiResponse<CategoryItem>>(`/categories/${id}`, payload)
  return res.data.data
}

export async function deleteCategoryApi(id: number): Promise<void> {
  await apiClient.delete(`/categories/${id}`)
}

export async function listUnitsApi(
  params: {
    keyword?: string
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<UnitItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<UnitItem>>>('/units', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      page: params.page,
      size: params.size,
    },
  })
  return res.data.data
}

export async function createUnitApi(payload: {
  code: string
  name: string
  description?: string
}): Promise<UnitItem> {
  const res = await apiClient.post<ApiResponse<UnitItem>>('/units', payload)
  return res.data.data
}

export async function updateUnitApi(
  id: number,
  payload: { name: string; description?: string },
): Promise<UnitItem> {
  const res = await apiClient.put<ApiResponse<UnitItem>>(`/units/${id}`, payload)
  return res.data.data
}

export async function deleteUnitApi(id: number): Promise<void> {
  await apiClient.delete(`/units/${id}`)
}
