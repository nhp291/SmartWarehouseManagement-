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
        'inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-[11px] font-semibold tracking-wide whitespace-nowrap',
        STATUS_TONE_CLASSES[resolvedTone],
        className,
      )}
    >
      <span className="size-1.5 shrink-0 rounded-full bg-current shadow-[0_0_5px_currentColor]" />
      {label ?? status.replace(/_/g, ' ')}
    </span>
  )
}
