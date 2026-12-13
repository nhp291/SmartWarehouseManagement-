import { cn } from 'cn'
import { resolveStatusTone, STATUS_TONE_CLASSES, type StatusTone } from '@/design-system/tokens'

interface StatusBadgeProps {
  status: string
  tone?: StatusTone
  label?: string
  className?: string
}

export function StatusBadge({ status, tone, label, className }: StatusBadgeProps) {
  const resolvedTone = tone ?? resolveStatusTone(status)
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium whitespace-nowrap',
        STATUS_TONE_CLASSES[resolvedTone],
        className,
      )}
    >
      <span className="size-1.5 rounded-full bg-current opacity-80" />
      {label ?? status.replace(/_/g, ' ')}
    </span>
  )
}
