import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export type StocktakeStatus = 'DRAFT' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED'
export type StockAdjustmentStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'CONFIRMED'
  | 'CANCELLED'
export type StockTransferStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'APPROVED'
  | 'IN_TRANSIT'
  | 'PARTIALLY_RECEIVED'
  | 'RECEIVED'
  | 'REJECTED'
  | 'CANCELLED'

export interface StocktakeItem {
  id: number
  stocktakeNumber: string
  warehouseId: number
  warehouseName: string
  status: StocktakeStatus
  notes: string | null
  startedAt: string | null
  completedAt: string | null
  completedBy: string | null
  createdBy: string
  createdAt: string
  items: Array<{
    id: number
    productId: number
    productSku: string
    productName: string
    locationId: number | null
    systemQuantity: number
    countedQuantity: number | null
    varianceQuantity: number | null
    varianceReason: string | null
    countedBy: string | null
  }>
}

export interface StockAdjustmentItem {
  id: number
  adjustmentNumber: string
  warehouseId: number
  warehouseName: string
  stocktakeId: number | null
  status: StockAdjustmentStatus
  reason: string
  evidenceNote: string | null
  submittedBy: string | null
  approvedBy: string | null
  rejectionReason: string | null
  confirmedBy: string | null
  createdBy: string
  createdAt: string
  items: Array<{
    id: number
    productId: number
    productSku: string
    productName: string
    locationId: number | null
    lotNumber: string | null
    quantityDelta: number
    unitCost: number | null
    reason: string | null
  }>
}

export interface StockTransferItem {
  id: number
  transferNumber: string
  sourceWarehouseId: number
  sourceWarehouseName: string
  destWarehouseId: number
  destWarehouseName: string
  status: StockTransferStatus
  notes: string | null
  submittedBy: string | null
  approvedBy: string | null
  rejectionReason: string | null
  dispatchedBy: string | null
  receivedBy: string | null
  createdBy: string
  createdAt: string
  items: Array<{
    id: number
    productId: number
    productSku: string
    productName: string
    sourceLocationId: number | null
    destLocationId: number | null
    lotNumber: string | null
    requestedQuantity: number
    shippedQuantity: number
    receivedQuantity: number
    damagedQuantity: number
    remainingToReceive: number
  }>
}

export async function listStocktakesApi(
  params: {
    keyword?: string
    status?: StocktakeStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<StocktakeItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<StocktakeItem>>>('/stocktakes', {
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

export async function createStocktakeApi(payload: {
  warehouseId: number
  notes?: string
  items: Array<{ productId: number; locationId?: number }>
}): Promise<StocktakeItem> {
  const res = await apiClient.post<ApiResponse<StocktakeItem>>('/stocktakes', payload)
  return res.data.data
}

export async function startStocktakeApi(id: number): Promise<StocktakeItem> {
  const res = await apiClient.post<ApiResponse<StocktakeItem>>(`/stocktakes/${id}/start`)
  return res.data.data
}

export async function recordStocktakeCountsApi(
  id: number,
  counts: Array<{ stocktakeItemId: number; countedQuantity: number; varianceReason?: string }>,
): Promise<StocktakeItem> {
  const res = await apiClient.post<ApiResponse<StocktakeItem>>(`/stocktakes/${id}/counts`, {
    counts,
  })
  return res.data.data
}

export async function completeStocktakeApi(id: number): Promise<StocktakeItem> {
  const res = await apiClient.post<ApiResponse<StocktakeItem>>(`/stocktakes/${id}/complete`)
  return res.data.data
}

export async function requestStocktakeAdjustmentApi(id: number): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>(
    `/stocktakes/${id}/request-adjustment`,
  )
  return res.data.data
}

export async function cancelStocktakeApi(id: number): Promise<StocktakeItem> {
  const res = await apiClient.post<ApiResponse<StocktakeItem>>(`/stocktakes/${id}/cancel`)
  return res.data.data
}

export async function listAdjustmentsApi(
  params: {
    keyword?: string
    status?: StockAdjustmentStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<StockAdjustmentItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<StockAdjustmentItem>>>('/adjustments', {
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

export async function createAdjustmentApi(payload: {
  warehouseId: number
  reason: string
  evidenceNote?: string
  items: Array<{
    productId: number
    quantityDelta: number
    unitCost?: number
    reason?: string
  }>
}): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>('/adjustments', payload)
  return res.data.data
}

export async function submitAdjustmentApi(id: number): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>(`/adjustments/${id}/submit`)
  return res.data.data
}

export async function approveAdjustmentApi(id: number): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>(`/adjustments/${id}/approve`)
  return res.data.data
}

export async function rejectAdjustmentApi(
  id: number,
  reason: string,
): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>(`/adjustments/${id}/reject`, {
    reason,
  })
  return res.data.data
}

export async function confirmAdjustmentApi(id: number): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>(`/adjustments/${id}/confirm`)
  return res.data.data
}

export async function cancelAdjustmentApi(id: number): Promise<StockAdjustmentItem> {
  const res = await apiClient.post<ApiResponse<StockAdjustmentItem>>(`/adjustments/${id}/cancel`)
  return res.data.data
}

export async function listTransfersApi(
  params: {
    keyword?: string
    status?: StockTransferStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<StockTransferItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<StockTransferItem>>>('/transfers', {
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

export async function createTransferApi(payload: {
  sourceWarehouseId: number
  destWarehouseId: number
  notes?: string
  items: Array<{ productId: number; requestedQuantity: number; lotNumber?: string }>
}): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>('/transfers', payload)
  return res.data.data
}

export async function submitTransferApi(id: number): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>(`/transfers/${id}/submit`)
  return res.data.data
}

export async function approveTransferApi(id: number): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>(`/transfers/${id}/approve`)
  return res.data.data
}

export async function rejectTransferApi(id: number, reason: string): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>(`/transfers/${id}/reject`, {
    reason,
  })
  return res.data.data
}

export async function dispatchTransferApi(id: number): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>(`/transfers/${id}/dispatch`)
  return res.data.data
}

export async function receiveTransferApi(
  id: number,
  items: Array<{ transferItemId: number; receivedQuantity: number; damagedQuantity?: number }>,
): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>(`/transfers/${id}/receive`, {
    items,
  })
  return res.data.data
}

export async function cancelTransferApi(id: number): Promise<StockTransferItem> {
  const res = await apiClient.post<ApiResponse<StockTransferItem>>(`/transfers/${id}/cancel`)
  return res.data.data
}
