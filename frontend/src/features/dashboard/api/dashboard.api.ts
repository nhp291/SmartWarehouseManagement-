import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export interface RecentActivityItem {
  source: string
  code: string
  description: string
  actor: string
  occurredAt: string
}

export interface DashboardSummary {
  totalProducts: number
  totalWarehouses: number
  totalInventoryValue: number
  totalPurchaseOrders: number
  totalSalesOrders: number
  lowStockProducts: number
  outOfStockProducts: number
  totalInboundQuantity: number
  totalOutboundQuantity: number
  recentActivities: RecentActivityItem[]
}

export interface InboundOutboundPoint {
  date: string
  inboundQuantity: number
  outboundQuantity: number
}

export interface ProductPerformanceItem {
  productId: number
  sku: string
  productName: string
  quantity: number
  amount: number
}

export interface WarehouseOption {
  id: number
  code: string
  name: string
}

export interface DashboardFilterParams {
  warehouseId?: number
  fromDate?: string
  toDate?: string
}

export async function fetchDashboardSummary(
  params: DashboardFilterParams,
): Promise<DashboardSummary> {
  const res = await apiClient.get<ApiResponse<DashboardSummary>>('/dashboard/summary', {
    params,
  })
  return res.data.data
}

export async function fetchInboundOutboundChart(
  params: DashboardFilterParams,
): Promise<InboundOutboundPoint[]> {
  const res = await apiClient.get<ApiResponse<InboundOutboundPoint[]>>(
    '/dashboard/inbound-outbound-chart',
    { params },
  )
  return res.data.data
}

export async function fetchTopSellingProducts(
  params: DashboardFilterParams & { limit?: number },
): Promise<ProductPerformanceItem[]> {
  const res = await apiClient.get<ApiResponse<ProductPerformanceItem[]>>(
    '/dashboard/top-selling',
    { params: { limit: 6, ...params } },
  )
  return res.data.data
}

export async function fetchSlowMovingProducts(
  params: { warehouseId?: number; days?: number; limit?: number },
): Promise<ProductPerformanceItem[]> {
  const res = await apiClient.get<ApiResponse<ProductPerformanceItem[]>>(
    '/dashboard/slow-moving',
    { params: { days: 30, limit: 6, ...params } },
  )
  return res.data.data
}

export async function fetchWarehouseOptions(): Promise<WarehouseOption[]> {
  const res = await apiClient.get<ApiResponse<PageResponse<WarehouseOption>>>('/warehouses', {
    params: { page: 0, size: 100 },
  })
  return res.data.data.items
}
