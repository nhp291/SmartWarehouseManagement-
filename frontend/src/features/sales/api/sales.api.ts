import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export type SalesOrderStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'PROCESSING'
  | 'SHIPPED'
  | 'COMPLETED'
  | 'CANCELLED'

export type GoodsIssueStatus = 'DRAFT' | 'PENDING' | 'CONFIRMED' | 'CANCELLED'
export type DeliveryStatus = 'PREPARING' | 'DISPATCHED' | 'DELIVERED'

export interface SalesOrderLine {
  id: number
  productId: number
  productSku: string
  productName: string
  orderedQuantity: number
  issuedQuantity: number
  remainingQuantity: number
  unitPrice: number
  lineTotal: number
}

export interface SalesOrderItem {
  id: number
  soNumber: string
  customerId: number
  customerName: string
  warehouseId: number
  warehouseName: string
  orderDate: string
  requestedDeliveryDate: string | null
  status: SalesOrderStatus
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
  items: SalesOrderLine[]
}

export interface CreateSalesOrderPayload {
  customerId: number
  warehouseId: number
  orderDate?: string
  requestedDeliveryDate?: string
  notes?: string
  items: Array<{
    productId: number
    orderedQuantity: number
    unitPrice?: number
  }>
}

export interface GoodsIssueLine {
  id: number
  soItemId: number
  productId: number
  productSku: string
  productName: string
  locationId: number | null
  lotNumber: string | null
  requestedQuantity: number
  issuedQuantity: number
  unitPrice: number
}

export interface GoodsIssueItem {
  id: number
  issueNumber: string
  salesOrderId: number
  soNumber: string | null
  warehouseId: number
  warehouseName: string
  status: GoodsIssueStatus
  deliveryStatus: DeliveryStatus
  notes: string | null
  preparedBy: string | null
  submittedBy: string | null
  submittedAt: string | null
  confirmedBy: string | null
  confirmedAt: string | null
  createdBy: string
  createdAt: string
  version: number
  items: GoodsIssueLine[]
}

export interface CreateGoodsIssuePayload {
  salesOrderId: number
  notes?: string
  items: Array<{
    soItemId: number
    locationId?: number
    lotNumber?: string
    issuedQuantity: number
  }>
}

export async function listSalesOrdersApi(
  params: {
    keyword?: string
    warehouseId?: number
    status?: SalesOrderStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<SalesOrderItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<SalesOrderItem>>>('/sales', {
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

export async function createSalesOrderApi(
  payload: CreateSalesOrderPayload,
): Promise<SalesOrderItem> {
  const res = await apiClient.post<ApiResponse<SalesOrderItem>>('/sales', payload)
  return res.data.data
}

export async function updateSalesOrderApi(
  id: number,
  payload: CreateSalesOrderPayload,
): Promise<SalesOrderItem> {
  const res = await apiClient.put<ApiResponse<SalesOrderItem>>(`/sales/${id}`, payload)
  return res.data.data
}

export async function submitSalesOrderApi(id: number): Promise<SalesOrderItem> {
  const res = await apiClient.post<ApiResponse<SalesOrderItem>>(`/sales/${id}/submit`)
  return res.data.data
}

export async function approveSalesOrderApi(id: number): Promise<SalesOrderItem> {
  const res = await apiClient.post<ApiResponse<SalesOrderItem>>(`/sales/${id}/approve`)
  return res.data.data
}

export async function rejectSalesOrderApi(id: number, reason: string): Promise<SalesOrderItem> {
  const res = await apiClient.post<ApiResponse<SalesOrderItem>>(`/sales/${id}/reject`, {
    reason,
  })
  return res.data.data
}

export async function cancelSalesOrderApi(id: number): Promise<SalesOrderItem> {
  const res = await apiClient.post<ApiResponse<SalesOrderItem>>(`/sales/${id}/cancel`)
  return res.data.data
}

export async function completeSalesOrderApi(id: number): Promise<SalesOrderItem> {
  const res = await apiClient.post<ApiResponse<SalesOrderItem>>(`/sales/${id}/complete`)
  return res.data.data
}

export async function deleteSalesOrderApi(id: number): Promise<void> {
  await apiClient.delete(`/sales/${id}`)
}

export async function listGoodsIssuesApi(
  params: {
    keyword?: string
    warehouseId?: number
    status?: GoodsIssueStatus | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<GoodsIssueItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<GoodsIssueItem>>>('/issues', {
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

export async function createGoodsIssueApi(
  payload: CreateGoodsIssuePayload,
): Promise<GoodsIssueItem> {
  const res = await apiClient.post<ApiResponse<GoodsIssueItem>>('/issues', payload)
  return res.data.data
}

export async function submitGoodsIssueApi(id: number): Promise<GoodsIssueItem> {
  const res = await apiClient.post<ApiResponse<GoodsIssueItem>>(`/issues/${id}/submit`)
  return res.data.data
}

export async function confirmGoodsIssueApi(id: number): Promise<GoodsIssueItem> {
  const res = await apiClient.post<ApiResponse<GoodsIssueItem>>(`/issues/${id}/confirm`)
  return res.data.data
}

export async function deliverGoodsIssueApi(id: number): Promise<GoodsIssueItem> {
  const res = await apiClient.post<ApiResponse<GoodsIssueItem>>(`/issues/${id}/deliver`)
  return res.data.data
}

export async function cancelGoodsIssueApi(id: number): Promise<GoodsIssueItem> {
  const res = await apiClient.post<ApiResponse<GoodsIssueItem>>(`/issues/${id}/cancel`)
  return res.data.data
}
