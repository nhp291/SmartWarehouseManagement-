import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { useAuthStore } from '@/stores/auth.store'
import { ApiClientError, type ApiResponse } from '@/types/api'
import type { AuthTokenResponse } from '@/types/auth'

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8081/api/v1'

const AUTH_SKIP_REFRESH_PATHS = [
  '/auth/login',
  '/auth/refresh',
  '/auth/forgot-password',
  '/auth/verify-reset-token',
  '/auth/reset-password',
]

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
})

let activeRefreshPromise: Promise<string | null> | null = null

export async function performTokenRefresh(): Promise<string | null> {
  if (activeRefreshPromise) {
    return activeRefreshPromise
  }

  const { refreshToken, setSession, clearSession } = useAuthStore.getState()
  if (!refreshToken) {
    clearSession()
    return null
  }

  activeRefreshPromise = axios
    .post<ApiResponse<AuthTokenResponse>>(
      `${API_BASE_URL}/auth/refresh`,
      { refreshToken },
      {
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        timeout: 10000,
      },
    )
    .then((res) => {
      if (res.data.success && res.data.data?.accessToken) {
        setSession(res.data.data)
        return res.data.data.accessToken
      }
      clearSession()
      return null
    })
    .catch(() => {
      clearSession()
      return null
    })
    .finally(() => {
      activeRefreshPromise = null
    })

  return activeRefreshPromise
}

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = useAuthStore.getState().accessToken
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

interface RetryableRequestConfig extends InternalAxiosRequestConfig {
  _retry?: boolean
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiResponse<unknown>>) => {
    const originalConfig = error.config as RetryableRequestConfig | undefined
    const requestUrl = originalConfig?.url ?? ''
    const shouldSkipRefresh = AUTH_SKIP_REFRESH_PATHS.some((path) =>
      requestUrl.includes(path),
    )

    if (
      error.response?.status === 401 &&
      originalConfig &&
      !originalConfig._retry &&
      !shouldSkipRefresh &&
      useAuthStore.getState().refreshToken
    ) {
      originalConfig._retry = true
      const newAccessToken = await performTokenRefresh()
      if (newAccessToken) {
        originalConfig.headers.Authorization = `Bearer ${newAccessToken}`
        return apiClient(originalConfig)
      }
    }

    return Promise.reject(normalizeApiError(error))
  },
)

export function normalizeApiError(error: unknown): ApiClientError {
  if (error instanceof ApiClientError) {
    return error
  }
  if (axios.isAxiosError<ApiResponse<unknown>>(error)) {
    const status = error.response?.status ?? 0
    const body = error.response?.data
    if (body && typeof body === 'object' && 'code' in body) {
      return new ApiClientError({
        message: body.message || error.message || 'Request failed',
        status,
        code: body.code || 'ERR_UNKNOWN',
        fieldErrors: body.errors ?? [],
        traceId: body.traceId ?? null,
      })
    }
    if (status === 0) {
      return new ApiClientError({
        message: 'Không thể kết nối đến máy chủ Backend. Vui lòng kiểm tra kết nối mạng.',
        status: 0,
        code: 'ERR_NETWORK',
      })
    }
    return new ApiClientError({
      message: error.message || 'Unexpected HTTP error',
      status,
      code: 'ERR_HTTP',
    })
  }
  if (error instanceof Error) {
    return new ApiClientError({
      message: error.message,
      status: 0,
      code: 'ERR_CLIENT',
    })
  }
  return new ApiClientError({
    message: 'Đã xảy ra lỗi không xác định',
    status: 0,
    code: 'ERR_UNKNOWN',
  })
}
