import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export interface DailyDemandPoint {
  date: string
  outbound_quantity: number
}

export interface ForecastDayItem {
  day_index: number
  forecast_date: string | null
  predicted_quantity: number
  lower_bound: number | null
  upper_bound: number | null
}

export interface ForecastEvaluationMetrics {
  holdout_days: number
  mae: number | null
  rmse: number | null
  wape: number | null
  mape: number | null
  baseline_model: string
  baseline_mae: number | null
  baseline_rmse: number | null
  candidates_evaluated: string[]
}

export interface ForecastResult {
  product_id: number
  sku: string
  product_name: string | null
  warehouse_id: number | null
  horizon_days: number
  predicted_total_demand: number
  daily_average_demand: number
  confidence_score: number
  method: string
  data_quality: string
  warning: string | null
  generated_at: string
  evaluation_metrics: ForecastEvaluationMetrics | null
  history_series: DailyDemandPoint[]
  daily_forecast: ForecastDayItem[]
}

export interface ReorderRecommendationItem {
  product_id: number
  sku: string
  product_name: string
  warehouse_id: number
  warehouse_name: string | null
  unit_code: string | null
  current_stock: number
  reserved_stock: number
  available_quantity: number
  incoming_quantity: number
  min_stock_level: number
  safety_stock: number
  forecast_demand: number
  reorder_point: number
  days_of_supply: number | null
  recommended_order_quantity: number
  urgency: string
  suggested_supplier_id: number | null
  suggested_supplier_name: string | null
  lead_time_days: number
  rationale: string
  generated_at: string
}

export interface ReorderResult {
  recommendations: ReorderRecommendationItem[]
  skipped_covered_by_incoming: number | null
  generated_at: string
}

export interface AnomalyFinding {
  anomaly_type: string
  severity: string
  product_id: number
  sku: string
  product_name: string | null
  warehouse_id: number
  warehouse_name: string | null
  metric_value: number
  expected_value: number | null
  description: string
  recommendation: string | null
  detected_at: string
}

export interface AnomalyResult {
  anomalies: AnomalyFinding[]
  detected_at: string
}

export interface AiInventoryAlertItem {
  id: number
  productId: number
  sku: string
  productName: string
  warehouseId: number
  warehouseName: string
  alertType: string
  severity: string
  actualValue: number
  expectedValue: number | null
  description: string
  recommendation: string | null
  status: string
  handledBy: string | null
  handledAt: string | null
  detectedAt: string
}

export interface AiOverviewResponse {
  openAlertsTotal: number
  criticalAlertsCount: number
  stockRiskCount: number
  overstockOrSlowCount: number
  latestReorderCount: number
  totalForecastRuns: number
  lastAnalysisAt: string | null
  alertBreakdownByType: Record<string, number>
  recentAlerts: AiInventoryAlertItem[]
}

export interface AssistantTableBlock {
  title: string
  columns: string[]
  rows: string[][]
}

export interface AssistantResult {
  answer: string
  intent: string
  used_scopes: string[]
  denied_scopes: string[]
  suggestions: string[]
  data_tables: AssistantTableBlock[]
  llm_used: boolean | null
  llm_provider: string | null
  generated_at: string
  conversation_id: number | null
  conversation_title: string | null
}

export interface AiConversationItem {
  id: number
  title: string
  warehouseId: number | null
  createdAt: string
  updatedAt: string
}

export interface AiMessageItem {
  id: number
  conversationId: number
  role: 'USER' | 'ASSISTANT'
  content: string
  intent: string | null
  usedScopes: string[]
  deniedScopes: string[]
  suggestions: string[]
  dataTables: AssistantTableBlock[]
  llmUsed: boolean | null
  llmProvider: string | null
  createdAt: string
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

export async function fetchAiOverviewApi(): Promise<AiOverviewResponse> {
  const res = await apiClient.get<ApiResponse<AiOverviewResponse>>('/ai/overview')
  return res.data.data
}

export async function runForecastApi(payload: {
  productId: number
  warehouseId?: number
  horizonDays: 7 | 14 | 30
}): Promise<ForecastResult> {
  const res = await apiClient.post<ApiResponse<ForecastResult>>('/ai/forecast/generate', payload)
  return res.data.data
}

export async function runReorderScanApi(payload: {
  warehouseId?: number
  lookbackDays?: number
  reviewPeriodDays?: number
}): Promise<ReorderResult> {
  const res = await apiClient.post<ApiResponse<ReorderResult>>(
    '/ai/reorder-recommendations/generate',
    payload,
  )
  return res.data.data
}

export async function runAnomalyScanApi(payload: {
  warehouseId?: number
  lookbackDays?: number
  slowMovingDays?: number
  overstockDays?: number
}): Promise<AnomalyResult> {
  const res = await apiClient.post<ApiResponse<AnomalyResult>>('/ai/inventory-alerts/detect', payload)
  return res.data.data
}

export async function listInventoryAlertsApi(params: {
  status?: string
  severity?: string
  alertType?: string
  warehouseId?: number
  page: number
  size: number
}): Promise<PageResponse<AiInventoryAlertItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<AiInventoryAlertItem>>>(
    '/ai/inventory-alerts',
    {
      params: {
        status: params.status || undefined,
        severity: params.severity || undefined,
        alertType: params.alertType || undefined,
        warehouseId: params.warehouseId || undefined,
        page: params.page,
        size: params.size,
      },
    },
  )
  return res.data.data
}

export async function updateAlertStatusApi(
  id: number,
  status: 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED' | 'DISMISSED',
): Promise<AiInventoryAlertItem> {
  const res = await apiClient.patch<ApiResponse<AiInventoryAlertItem>>(
    `/ai/inventory-alerts/${id}/status`,
    { status },
  )
  return res.data.data
}

export async function askAiAssistantApi(payload: {
  question: string
  warehouseId?: number
  conversationId?: number
}): Promise<AssistantResult> {
  const res = await apiClient.post<ApiResponse<AssistantResult>>('/ai/chat', payload, {
    timeout: 60000,
  })
  return res.data.data
}

export async function listConversationsApi(params: {
  page: number
  size: number
}): Promise<PageResponse<AiConversationItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<AiConversationItem>>>(
    '/ai/conversations',
    { params },
  )
  return res.data.data
}

export async function getConversationMessagesApi(id: number): Promise<AiMessageItem[]> {
  const res = await apiClient.get<ApiResponse<AiMessageItem[]>>(
    `/ai/conversations/${id}/messages`,
  )
  return res.data.data
}

export async function deleteConversationApi(id: number): Promise<void> {
  await apiClient.delete(`/ai/conversations/${id}`)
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
