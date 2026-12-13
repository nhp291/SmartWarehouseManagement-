export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger'

export const STATUS_TONE_CLASSES: Record<StatusTone, string> = {
  neutral:
    'border-border bg-muted/80 text-muted-foreground dark:bg-muted/50',
  info:
    'border-info/25 bg-info/10 text-info dark:border-info/30 dark:bg-info/15',
  success:
    'border-success/25 bg-success/10 text-success dark:border-success/30 dark:bg-success/15',
  warning:
    'border-warning/30 bg-warning/15 text-warning-foreground dark:text-warning dark:border-warning/30 dark:bg-warning/15',
  danger:
    'border-destructive/25 bg-destructive/10 text-destructive dark:border-destructive/30 dark:bg-destructive/15',
}

export function resolveStatusTone(status: string): StatusTone {
  const normalized = status.trim().toUpperCase()
  switch (normalized) {
    case 'ACTIVE':
    case 'APPROVED':
    case 'CONFIRMED':
    case 'RECEIVED':
    case 'COMPLETED':
    case 'DELIVERED':
    case 'SUCCESS':
    case 'UP':
    case 'LOW':
      return 'success'
    case 'PENDING':
    case 'IN_PROGRESS':
    case 'PARTIALLY_RECEIVED':
    case 'PROCESSING':
    case 'IN_TRANSIT':
    case 'MEDIUM':
      return 'warning'
    case 'DRAFT':
    case 'PREPARING':
    case 'DISPATCHED':
    case 'SHIPPED':
    case 'INFO':
      return 'info'
    case 'LOCKED':
    case 'REJECTED':
    case 'CANCELLED':
    case 'INACTIVE':
    case 'FAILURE':
    case 'HIGH':
    case 'CRITICAL':
    case 'DOWN':
      return 'danger'
    default:
      return 'neutral'
  }
}

export function formatCurrency(value: number | null | undefined): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return '0'
  }
  return new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 0,
  }).format(value)
}

export function formatNumber(value: number | null | undefined, maxFractionDigits = 2): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return '0'
  }
  return new Intl.NumberFormat('vi-VN', {
    maximumFractionDigits: maxFractionDigits,
  }).format(value)
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('vi-VN', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(date)
}

export function formatDate(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('vi-VN', {
    dateStyle: 'short',
  }).format(date)
}
