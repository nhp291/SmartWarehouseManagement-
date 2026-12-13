import { apiClient } from '@/lib/axios'
import type { ApiResponse } from '@/types/api'

export type ReportExportType = 'INVENTORY' | 'MOVEMENTS' | 'PURCHASES' | 'SALES'

export interface InventoryReportRow {
  productId: number
  sku: string
  productName: string
  categoryName: string | null
  warehouseId: number
  warehouseName: string
  quantityOnHand: number
  quantityReserved: number
  quantityAvailable: number
  quantityInTransit: number
  averageUnitCost: number
  totalValue: number
  minStockLevel: number
}

export interface MovementReportRow {
  movementCode: string
  movementType: string
  referenceCode: string | null
  sku: string
  productName: string
  warehouseName: string
  quantityDelta: number
  unitCost: number
  performedBy: string | null
  movementAt: string
}

export interface PurchaseReportRow {
  id: number
  poNumber: string
  supplierName: string
  warehouseName: string
  orderDate: string
  status: string
  totalAmount: number
}

export interface SalesReportRow {
  id: number
  soNumber: string
  customerName: string
  warehouseName: string
  orderDate: string
  status: string
  totalAmount: number
}

export interface SupplierPerformanceRow {
  supplierId: number
  supplierCode: string
  supplierName: string
  totalOrders: number
  receivedOrders: number
  totalSpend: number
}

export async function fetchInventoryReportApi(params: {
  warehouseId?: number
  categoryId?: number
  productId?: number
}): Promise<InventoryReportRow[]> {
  const res = await apiClient.get<ApiResponse<InventoryReportRow[]>>('/reports/inventory', {
    params: {
      warehouseId: params.warehouseId || undefined,
      categoryId: params.categoryId || undefined,
      productId: params.productId || undefined,
    },
  })
  return res.data.data
}

export async function fetchMovementReportApi(params: {
  warehouseId?: number
  productId?: number
  movementType?: string
  fromDate?: string
  toDate?: string
}): Promise<MovementReportRow[]> {
  const res = await apiClient.get<ApiResponse<MovementReportRow[]>>('/reports/movements', {
    params: {
      warehouseId: params.warehouseId || undefined,
      productId: params.productId || undefined,
      movementType: params.movementType || undefined,
      fromDate: params.fromDate || undefined,
      toDate: params.toDate || undefined,
    },
  })
  return res.data.data
}

export async function fetchPurchaseReportApi(params: {
  warehouseId?: number
  supplierId?: number
  status?: string
  fromDate?: string
  toDate?: string
}): Promise<PurchaseReportRow[]> {
  const res = await apiClient.get<ApiResponse<PurchaseReportRow[]>>('/reports/purchases', {
    params: {
      warehouseId: params.warehouseId || undefined,
      supplierId: params.supplierId || undefined,
      status: params.status || undefined,
      fromDate: params.fromDate || undefined,
      toDate: params.toDate || undefined,
    },
  })
  return res.data.data
}

export async function fetchSalesReportApi(params: {
  warehouseId?: number
  customerId?: number
  status?: string
  fromDate?: string
  toDate?: string
}): Promise<SalesReportRow[]> {
  const res = await apiClient.get<ApiResponse<SalesReportRow[]>>('/reports/sales', {
    params: {
      warehouseId: params.warehouseId || undefined,
      customerId: params.customerId || undefined,
      status: params.status || undefined,
      fromDate: params.fromDate || undefined,
      toDate: params.toDate || undefined,
    },
  })
  return res.data.data
}

export async function fetchSupplierPerformanceApi(params: {
  fromDate?: string
  toDate?: string
}): Promise<SupplierPerformanceRow[]> {
  const res = await apiClient.get<ApiResponse<SupplierPerformanceRow[]>>(
    '/reports/supplier-performance',
    {
      params: {
        fromDate: params.fromDate || undefined,
        toDate: params.toDate || undefined,
      },
    },
  )
  return res.data.data
}

export async function exportReportCsvApi(params: {
  type: ReportExportType
  warehouseId?: number
  fromDate?: string
  toDate?: string
}): Promise<Blob> {
  const res = await apiClient.get<Blob>('/reports/export', {
    params: {
      type: params.type,
      warehouseId: params.warehouseId || undefined,
      fromDate: params.fromDate || undefined,
      toDate: params.toDate || undefined,
    },
    responseType: 'blob',
  })
  return res.data
}
