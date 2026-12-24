import { apiClient, normalizeApiError, performTokenRefresh } from './axios'

export interface ServiceHealth {
  status: string
  error?: string
  details?: Record<string, unknown>
}

export interface EcosystemHealthResponse {
  service: string
  status: string
  database: ServiceHealth
  aiService: ServiceHealth
  timestamp: string
}

export async function fetchEcosystemHealth(): Promise<EcosystemHealthResponse> {
  const response = await apiClient.get<EcosystemHealthResponse>('/health/ecosystem')
  return response.data
}

export { apiClient, normalizeApiError, performTokenRefresh }
