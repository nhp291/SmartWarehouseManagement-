import { AlertTriangle, RotateCw } from 'lucide-react'
import { cn } from 'cn'
import { Button } from '@/components/ui/button'

interface ErrorStateProps {
  title?: string
  message: string
  code?: string
  onRetry?: () => void
  className?: string
}

export function ErrorState({
  title = 'Không thể tải dữ liệu',
  message,
  code,
  onRetry,
  className,
}: ErrorStateProps) {
  return (
    <div
      role="alert"
      className={cn(
        'flex flex-col items-center justify-center rounded-xl border border-destructive/25 bg-destructive/5 px-6 py-10 text-center',
        className,
      )}
    >
      <div className="mb-3 flex size-11 items-center justify-center rounded-full bg-destructive/15 text-destructive">
        <AlertTriangle className="size-5" />
      </div>
      <h3 className="text-sm font-semibold text-foreground">{title}</h3>
      <p className="mt-1 max-w-md text-xs text-muted-foreground">{message}</p>
      {code && (
        <span className="mt-2 rounded bg-muted px-2 py-0.5 font-mono text-[11px] text-muted-foreground">
          {code}
        </span>
      )}
      {onRetry && (
        <Button variant="outline" size="sm" onClick={onRetry} className="mt-4">
          <RotateCw className="size-3.5" />
          Thử lại
        </Button>
      )}
    </div>
  )
}
