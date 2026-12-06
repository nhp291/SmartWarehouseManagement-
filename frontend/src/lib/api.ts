export interface ServiceHealth {
  status: string;
  error?: string;
  details?: Record<string, unknown>;
}

export interface EcosystemHealthResponse {
  service: string;
  status: string;
  database: ServiceHealth;
  aiService: ServiceHealth;
  timestamp: string;
}

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1';

export async function fetchEcosystemHealth(): Promise<EcosystemHealthResponse> {
  const response = await fetch(`${API_BASE_URL}/health/ecosystem`, {
    headers: { Accept: 'application/json' },
  });

  if (!response.ok) {
    throw new Error(`Backend responded with status ${response.status}`);
  }

  return response.json() as Promise<EcosystemHealthResponse>;
}
