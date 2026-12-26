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
  safety_stock_method?: string
  eoq_quantity?: number | null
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

export interface AssistantAction {
  action_type: string
  label: string
  route: string
  payload?: Record<string, unknown>
}

export interface AssistantResult {
  answer: string
  intent: string
  used_scopes: string[]
  denied_scopes: string[]
  suggestions: string[]
  data_tables: AssistantTableBlock[]
  proposed_actions?: AssistantAction[]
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
  proposedActions?: AssistantAction[]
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

// --- New Supply Chain Intelligence, What-If, Briefing & OCR APIs ---

export interface ExpiryRiskItem {
  product_id: number
  sku: string
  product_name: string
  warehouse_id: number
  warehouse_name: string | null
  lot_number: string
  expiry_date: string
  days_until_expiry: number
  quantity_on_hand: number
  expected_consumption: number
  at_risk_quantity: number
  estimated_loss_value: number
  risk_level: string
  recommended_action: string
  rationale: string
}

export interface ExpiryRiskResult {
  items: ExpiryRiskItem[]
  total_at_risk_quantity: number
  total_estimated_loss_value: number
  generated_at: string
}

export interface RebalancingSuggestion {
  product_id: number
  sku: string
  product_name: string
  source_warehouse_id: number
  source_warehouse_name: string
  target_warehouse_id: number
  target_warehouse_name: string
  source_available: number
  target_available: number
  suggested_transfer_qty: number
  priority: string
  rationale: string
}

export interface RebalancingResult {
  suggestions: RebalancingSuggestion[]
  total_units_rebalanced: number
  generated_at: string
}

export interface SupplierScorecardItem {
  supplier_id: number
  supplier_code: string
  supplier_name: string
  total_orders: number
  otif_rate_pct: number
  fill_rate_pct: number
  predicted_lead_time_days: number
  lead_time_std_dev: number
  price_stability_score: number
  composite_score: number
  tier: string
  recommendation: string
}

export interface SupplierScorecardResult {
  suppliers: SupplierScorecardItem[]
  generated_at: string
}

export interface AbcXyzItem {
  product_id: number
  sku: string
  product_name: string
  category_name: string | null
  annual_value: number
  value_share_pct: number
  cumulative_share_pct: number
  demand_cv: number
  abc_class: string
  xyz_class: string
  segment: string
  recommended_service_level: number
  cycle_count_frequency: string
  policy_note: string
}

export interface AbcXyzResult {
  items: AbcXyzItem[]
  segment_counts: Record<string, number>
  generated_at: string
}

export interface WhatIfSkuImpact {
  product_id: number
  sku: string
  product_name: string
  warehouse_id: number
  warehouse_name: string
  baseline_days_of_supply: number | null
  simulated_days_of_supply: number | null
  will_stockout: boolean
  additional_order_qty: number
  estimated_budget_impact: number
  risk_level: string
}

export interface WhatIfResult {
  demand_multiplier: number
  lead_time_delta_days: number
  horizon_days: number
  at_risk_sku_count: number
  total_additional_units: number
  total_budget_impact: number
  impacts: WhatIfSkuImpact[]
  summary: string
  generated_at: string
}

export interface ShrinkagePatternFinding {
  pattern_type: string
  severity: string
  warehouse_id: number | null
  warehouse_name: string | null
  sku: string | null
  actor_username: string | null
  occurrence_count: number
  total_loss_quantity: number
  estimated_loss_value: number
  description: string
  recommendation: string
}

export interface ShrinkageAuditResult {
  findings: ShrinkagePatternFinding[]
  total_loss_value: number
  generated_at: string
}

export interface ExecutiveBriefingResult {
  headline: string
  summary: string
  priority_bullets: string[]
  llm_used: boolean
  llm_provider: string
  generated_at: string
}

export interface ExtractedReceiptLine {
  sku: string
  product_name: string | null
  extracted_quantity: number
  lot_number: string | null
  expiry_date: string | null
  expected_quantity: number | null
  matched_product_id: number | null
  match_status: string
}

export interface ReceiptOcrResult {
  po_number: string | null
  lines: ExtractedReceiptLine[]
  discrepancy_count: number
  extraction_method: string
  notes: string
  generated_at: string
}

export async function fetchExpiryRiskApi(params?: {
  warehouseId?: number
  horizonDays?: number
}): Promise<ExpiryRiskResult> {
  const res = await apiClient.get<ApiResponse<ExpiryRiskResult>>('/ai/expiry-risk', { params })
  return res.data.data
}

export async function fetchRebalancingApi(): Promise<RebalancingResult> {
  const res = await apiClient.get<ApiResponse<RebalancingResult>>('/ai/rebalancing')
  return res.data.data
}

export async function fetchSupplierScorecardApi(): Promise<SupplierScorecardResult> {
  const res = await apiClient.get<ApiResponse<SupplierScorecardResult>>('/ai/supplier-scorecard')
  return res.data.data
}

export async function fetchAbcXyzApi(params?: { warehouseId?: number }): Promise<AbcXyzResult> {
  const res = await apiClient.get<ApiResponse<AbcXyzResult>>('/ai/abc-xyz', { params })
  return res.data.data
}

export async function runWhatIfSimulationApi(payload: {
  warehouseId?: number
  demandMultiplier: number
  leadTimeDeltaDays: number
  horizonDays: number
}): Promise<WhatIfResult> {
  const res = await apiClient.post<ApiResponse<WhatIfResult>>('/ai/what-if', payload)
  return res.data.data
}

export async function fetchShrinkageAuditApi(params?: {
  warehouseId?: number
  lookbackDays?: number
}): Promise<ShrinkageAuditResult> {
  const res = await apiClient.get<ApiResponse<ShrinkageAuditResult>>('/ai/shrinkage-audit', { params })
  return res.data.data
}

export async function fetchExecutiveBriefingApi(): Promise<ExecutiveBriefingResult> {
  const res = await apiClient.get<ApiResponse<ExecutiveBriefingResult>>('/ai/briefing', {
    timeout: 45000,
  })
  return res.data.data
}

export async function verifyReceiptOcrApi(payload: {
  imageBase64?: string
  mimeType?: string
  rawText?: string
  poNumber?: string
}): Promise<ReceiptOcrResult> {
  const res = await apiClient.post<ApiResponse<ReceiptOcrResult>>('/ai/ocr-receipt', payload, {
    timeout: 60000,
  })
  return res.data.data
}
