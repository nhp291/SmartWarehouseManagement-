import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export type MovementType =
  | 'INBOUND_RECEIPT'
  | 'OUTBOUND_ISSUE'
  | 'ADJUSTMENT_IN'
  | 'ADJUSTMENT_OUT'
  | 'TRANSFER_OUT'
  | 'TRANSFER_IN'

export interface StockSummaryItem {
  productId: number
  productSku: string
  productName: string
  totalOnHand: number
  totalReserved: number
  totalAvailable: number
  totalInTransit: number
  minStockLevel: number
  totalValue: number
  lowStock: boolean
  outOfStock: boolean
}

export interface StockBalanceItem {
  id: number
  productId: number
  productSku: string
  productName: string
  warehouseId: number
  warehouseCode: string
  warehouseName: string
  locationId: number | null
  lotNumber: string | null
  expiryDate: string | null
  quantityOnHand: number
  quantityReserved: number
  quantityAvailable: number
  quantityInTransit: number
  averageUnitCost: number
  minStockLevel: number
  lowStock: boolean
  outOfStock: boolean
  lastMovementAt: string | null
}

export interface StockMovementItem {
  id: number
  movementCode: string
  productId: number
  productSku: string
  productName: string
  warehouseId: number
  warehouseCode: string
  locationId: number | null
  movementType: MovementType
  referenceType: string
  referenceId: number
  referenceCode: string
  lotNumber: string | null
  expiryDate: string | null
  quantityDelta: number
  unitCost: number
  balanceBefore: number
  balanceAfter: number
  reason: string | null
  performedBy: string
  movementAt: string
}

export interface InventoryValuation {
  totalValuation: number
  totalSkusInStock: number
  byWarehouse: Array<{
    warehouseId: number
    warehouseCode: string
    warehouseName: string
    totalQuantity: number
    totalValue: number
  }>
}

export async function fetchStockSummaryApi(
  params: {
    keyword?: string
    warehouseId?: number
    lowStockOnly?: boolean
    outOfStockOnly?: boolean
  },
  signal?: AbortSignal,
): Promise<StockSummaryItem[]> {
  const res = await apiClient.get<ApiResponse<StockSummaryItem[]>>('/inventory', {
    signal,
    params: {
      keyword: params.keyword || undefined,
      warehouseId: params.warehouseId || undefined,
      lowStockOnly: params.lowStockOnly || false,
      outOfStockOnly: params.outOfStockOnly || false,
    },
  })
  return res.data.data
}

export async function listStockBalancesApi(
  params: {
    keyword?: string
    warehouseId?: number
    lowStockOnly?: boolean
    outOfStockOnly?: boolean
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<StockBalanceItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<StockBalanceItem>>>(
    '/inventory/balances',
    {
      signal,
      params: {
        keyword: params.keyword || undefined,
        warehouseId: params.warehouseId || undefined,
        lowStockOnly: params.lowStockOnly || false,
        outOfStockOnly: params.outOfStockOnly || false,
        page: params.page,
        size: params.size,
      },
    },
  )
  return res.data.data
}

export async function listStockMovementsApi(
  params: {
    warehouseId?: number
    movementType?: MovementType | ''
    page: number
    size: number
  },
  signal?: AbortSignal,
): Promise<PageResponse<StockMovementItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<StockMovementItem>>>(
    '/inventory/movements',
    {
      signal,
      params: {
        warehouseId: params.warehouseId || undefined,
        movementType: params.movementType || undefined,
        page: params.page,
        size: params.size,
      },
    },
  )
  return res.data.data
}

export async function listExpiringStockApi(days: number): Promise<StockBalanceItem[]> {
  const res = await apiClient.get<ApiResponse<StockBalanceItem[]>>('/inventory/expiring', {
    params: { days },
  })
  return res.data.data
}

export async function fetchInventoryValuationApi(
  warehouseId?: number,
): Promise<InventoryValuation> {
  const res = await apiClient.get<ApiResponse<InventoryValuation>>('/inventory/valuation', {
    params: { warehouseId: warehouseId || undefined },
  })
  return res.data.data
}
