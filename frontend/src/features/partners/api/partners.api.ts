import { apiClient } from '@/lib/axios'
import type { RecordStatus } from '@/features/masterdata/api/masterdata.api'
import type { ApiResponse, PageResponse } from '@/types/api'

export interface PartnerItem {
  id: number
  code: string
  name: string
  contactName: string | null
  phone: string | null
  email: string | null
  address: string | null
  status: RecordStatus
  createdAt: string
  updatedAt: string
  version: number
}

export interface PartnerPayload {
  code: string
  name: string
  contactName?: string
  phone?: string
  email?: string
  address?: string
}

export interface SupplierPurchaseOrderSummary {
  id: number
  poNumber: string
  warehouseName: string
  orderDate: string
  status: string
  totalAmount: number
}

export interface SupplierReceiptSummary {
  id: number
  receiptNumber: string
  poNumber: string | null
  warehouseName: string
  status: string
  createdAt: string
}

export interface CustomerSalesOrderSummary {
  id: number
  soNumber: string
  warehouseName: string
  orderDate: string
  status: string
  totalAmount: number
}

export async function listPartnersApi(
  resource: 'suppliers' | 'customers',
  params: { keyword?: string; status?: RecordStatus | ''; page: number; size: number },
  signal?: AbortSignal,
): Promise<PageResponse<PartnerItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<PartnerItem>>>(`/${resource}`, {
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

export async function createPartnerApi(
  resource: 'suppliers' | 'customers',
  payload: PartnerPayload,
): Promise<PartnerItem> {
  const res = await apiClient.post<ApiResponse<PartnerItem>>(`/${resource}`, payload)
  return res.data.data
}

export async function updatePartnerApi(
  resource: 'suppliers' | 'customers',
  id: number,
  payload: Omit<PartnerPayload, 'code'>,
): Promise<PartnerItem> {
  const res = await apiClient.put<ApiResponse<PartnerItem>>(`/${resource}/${id}`, payload)
  return res.data.data
}

export async function updatePartnerStatusApi(
  resource: 'suppliers' | 'customers',
  id: number,
  status: RecordStatus,
): Promise<PartnerItem> {
  const res = await apiClient.patch<ApiResponse<PartnerItem>>(`/${resource}/${id}/status`, {
    status,
  })
  return res.data.data
}

export async function deletePartnerApi(
  resource: 'suppliers' | 'customers',
  id: number,
): Promise<void> {
  await apiClient.delete(`/${resource}/${id}`)
}

export async function fetchSupplierPurchaseOrdersApi(
  supplierId: number,
): Promise<PageResponse<SupplierPurchaseOrderSummary>> {
  const res = await apiClient.get<ApiResponse<PageResponse<SupplierPurchaseOrderSummary>>>(
    `/suppliers/${supplierId}/purchase-orders`,
    { params: { page: 0, size: 20 } },
  )
  return res.data.data
}

export async function fetchSupplierGoodsReceiptsApi(
  supplierId: number,
): Promise<PageResponse<SupplierReceiptSummary>> {
  const res = await apiClient.get<ApiResponse<PageResponse<SupplierReceiptSummary>>>(
    `/suppliers/${supplierId}/goods-receipts`,
    { params: { page: 0, size: 20 } },
  )
  return res.data.data
}

export async function fetchCustomerSalesOrdersApi(
  customerId: number,
): Promise<PageResponse<CustomerSalesOrderSummary>> {
  const res = await apiClient.get<ApiResponse<PageResponse<CustomerSalesOrderSummary>>>(
    `/customers/${customerId}/sales-orders`,
    { params: { page: 0, size: 20 } },
  )
  return res.data.data
}
