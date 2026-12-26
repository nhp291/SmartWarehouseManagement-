import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export type PurchaseOrderStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'PARTIALLY_RECEIVED'
  | 'RECEIVED'
  | 'CANCELLED'

export type GoodsReceiptStatus = 'DRAFT' | 'PENDING' | 'CONFIRMED' | 'CANCELLED'

export interface PurchaseOrderLine {
  id: number
  productId: number
  productSku: string
  productName: string
  orderedQuantity: number
  receivedQuantity: number
  remainingQuantity: number
  unitPrice: number
  lineTotal: number
}

export interface PurchaseOrderItem {
  id: number
  poNumber: string
  supplierId: number
  supplierName: string
  warehouseId: number
  warehouseName: string
  orderDate: string
  expectedDate: string | null
  status: PurchaseOrderStatus
  totalAmount: number
  notes: string | null
  submittedBy: string | null
  submittedAt: string | null
  approvedBy: string | null
  approvedAt: string | null
  rejectionReason: string | null
  createdBy: string
  createdAt: string
  updatedAt: string
  version: number
  items: PurchaseOrderLine[]
}

export interface PurchaseOrderHistoryItem {
  id: number
  fromStatus: string | null
  toStatus: string
  action: string
  actorUsername: string
  comment: string | null
  actedAt: string
}

export interface CreatePurchaseOrderPayload {
  supplierId: number
  warehouseId: number
  orderDate?: string
  expectedDate?: string
  notes?: string
  items: Array<{
    productId: number
    orderedQuantity: number
    unitPrice: number
  }>
}

export interface GoodsReceiptLine {
  id: number
  poItemId: number
  productId: number
  productSku: string
  productName: string
  locationId: number | null
  lotNumber: string | null
  expiryDate: string | null
  expectedQuantity: number
  receivedQuantity: number
  shortageQuantity: number
  damagedQuantity: number
  unitCost: number
  conditionNotes: string | null
}

export interface GoodsReceiptItem {
  id: number
  receiptNumber: string
  purchaseOrderId: number
  poNumber: string | null
  warehouseId: number
  warehouseName: string
  status: GoodsReceiptStatus
  notes: string | null
  receivedBy: string | null
  submittedBy: string | null
  submittedAt: string | null
  confirmedBy: string | null
  confirmedAt: string | null
  createdBy: string
  createdAt: string
  version: number
  items: GoodsReceiptLine[]
}

export interface CreateGoodsReceiptPayload {
  purchaseOrderId: number
  notes?: string
  items: Array<{
    poItemId: number
    locationId?: number
    lotNumber?: string
    expiryDate?: string
    receivedQuantity: number
    shortageQuantity?: number
    damagedQuantity?: number
    conditionNotes?: string
  }>
}

export async function listPurchaseOrdersApi(
  params: {
    keyword?: string
    warehouseId?: number
    status?: PurchaseOrderStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<PurchaseOrderItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<PurchaseOrderItem>>>('/purchases', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      warehouseId: params.warehouseId || undefined,
      status: params.status || undefined,
      page: params.page,
      size: params.size,
    },
  })
  return res.data.data
}

export async function createPurchaseOrderApi(
  payload: CreatePurchaseOrderPayload,
): Promise<PurchaseOrderItem> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderItem>>('/purchases', payload)
  return res.data.data
}

export async function updatePurchaseOrderApi(
  id: number,
  payload: CreatePurchaseOrderPayload,
): Promise<PurchaseOrderItem> {
  const res = await apiClient.put<ApiResponse<PurchaseOrderItem>>(`/purchases/${id}`, payload)
  return res.data.data
}

export async function submitPurchaseOrderApi(id: number): Promise<PurchaseOrderItem> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderItem>>(`/purchases/${id}/submit`)
  return res.data.data
}

export async function approvePurchaseOrderApi(id: number): Promise<PurchaseOrderItem> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderItem>>(`/purchases/${id}/approve`)
  return res.data.data
}

export async function rejectPurchaseOrderApi(
  id: number,
  reason: string,
): Promise<PurchaseOrderItem> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderItem>>(`/purchases/${id}/reject`, {
    reason,
  })
  return res.data.data
}

export async function cancelPurchaseOrderApi(id: number): Promise<PurchaseOrderItem> {
  const res = await apiClient.post<ApiResponse<PurchaseOrderItem>>(`/purchases/${id}/cancel`)
  return res.data.data
}

export async function deletePurchaseOrderApi(id: number): Promise<void> {
  await apiClient.delete(`/purchases/${id}`)
}

export async function fetchPurchaseOrderHistoryApi(
  id: number,
): Promise<PurchaseOrderHistoryItem[]> {
  const res = await apiClient.get<ApiResponse<PurchaseOrderHistoryItem[]>>(
    `/purchases/${id}/history`,
  )
  return res.data.data
}

export async function listGoodsReceiptsApi(
  params: {
    keyword?: string
    warehouseId?: number
    status?: GoodsReceiptStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<GoodsReceiptItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<GoodsReceiptItem>>>('/receipts', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      warehouseId: params.warehouseId || undefined,
      status: params.status || undefined,
      page: params.page,
      size: params.size,
    },
  })
  return res.data.data
}

export async function createGoodsReceiptApi(
  payload: CreateGoodsReceiptPayload,
): Promise<GoodsReceiptItem> {
  const res = await apiClient.post<ApiResponse<GoodsReceiptItem>>('/receipts', payload)
  return res.data.data
}

export async function submitGoodsReceiptApi(id: number): Promise<GoodsReceiptItem> {
  const res = await apiClient.post<ApiResponse<GoodsReceiptItem>>(`/receipts/${id}/submit`)
  return res.data.data
}

export async function confirmGoodsReceiptApi(id: number): Promise<GoodsReceiptItem> {
  const res = await apiClient.post<ApiResponse<GoodsReceiptItem>>(`/receipts/${id}/confirm`)
  return res.data.data
}

export async function cancelGoodsReceiptApi(id: number): Promise<GoodsReceiptItem> {
  const res = await apiClient.post<ApiResponse<GoodsReceiptItem>>(`/receipts/${id}/cancel`)
  return res.data.data
}
