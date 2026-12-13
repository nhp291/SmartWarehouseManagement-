export interface FieldErrorItem {
  field: string
  message: string
}

export interface ApiResponse<T> {
  success: boolean
  code: string
  message: string
  data: T
  errors: FieldErrorItem[]
  timestamp: string
  traceId: string | null
}

export interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export class ApiClientError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: FieldErrorItem[]
  readonly traceId: string | null

  constructor(params: {
    message: string
    status: number
    code: string
    fieldErrors?: FieldErrorItem[]
    traceId?: string | null
  }) {
    super(params.message)
    this.name = 'ApiClientError'
    this.status = params.status
    this.code = params.code
    this.fieldErrors = params.fieldErrors ?? []
    this.traceId = params.traceId ?? null
  }
}
