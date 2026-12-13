import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export interface ForecastDayItem {
  day_index: number
  predicted_quantity: number
}

export interface ForecastResult {
  product_id: number
  sku: string
  warehouse_id: number | null
  horizon_days: number
  predicted_total_demand: number
  daily_average_demand: number
  confidence_score: number
  method: string
  daily_forecast: ForecastDayItem[]
}

export interface ReorderRecommendationItem {
  product_id: number
  sku: string
  product_name: string
  warehouse_id: number
  available_quantity: number
  reorder_point: number
  days_of_supply: number | null
  recommended_order_quantity: number
  urgency: string
  suggested_supplier_id: number | null
  suggested_supplier_name: string | null
  rationale: string
}

export interface ReorderResult {
  recommendations: ReorderRecommendationItem[]
}

export interface AnomalyFinding {
  anomaly_type: string
  severity: string
  product_id: number
  sku: string
  warehouse_id: number
  metric_value: number
  description: string
}

export interface AnomalyResult {
  anomalies: AnomalyFinding[]
}

export interface AssistantResult {
  answer: string
  used_scopes: string[]
  denied_scopes: string[]
  suggestions: string[]
}

export interface AiHistoryItem {
  id: number
  recommendationType: string
  productId: number | null
  warehouseId: number | null
  horizonDays: number | null
  predictedDemand: number | null
  recommendedQty: number | null
  confidenceScore: number | null
  payloadJson: string
  requestedBy: string
  createdAt: string
}

export async function runForecastApi(payload: {
  productId: number
  warehouseId?: number
  horizonDays: 7 | 14 | 30
}): Promise<ForecastResult> {
  const res = await apiClient.post<ApiResponse<ForecastResult>>('/ai/forecast', payload)
  return res.data.data
}

export async function runReorderScanApi(payload: {
  warehouseId?: number
  lookbackDays?: number
}): Promise<ReorderResult> {
  const res = await apiClient.post<ApiResponse<ReorderResult>>(
    '/ai/reorder-recommendations',
    payload,
  )
  return res.data.data
}

export async function runAnomalyScanApi(payload: {
  warehouseId?: number
  lookbackDays?: number
  slowMovingDays?: number
}): Promise<AnomalyResult> {
  const res = await apiClient.post<ApiResponse<AnomalyResult>>('/ai/anomalies', payload)
  return res.data.data
}

export async function askAiAssistantApi(payload: {
  question: string
  warehouseId?: number
}): Promise<AssistantResult> {
  const res = await apiClient.post<ApiResponse<AssistantResult>>('/ai/assistant', payload)
  return res.data.data
}

export async function listAiHistoryApi(params: {
  type?: string
  page: number
  size: number
}): Promise<PageResponse<AiHistoryItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<AiHistoryItem>>>('/ai/history', {
    params: {
      type: params.type || undefined,
      page: params.page,
      size: params.size,
    },
  })
  return res.data.data
}
