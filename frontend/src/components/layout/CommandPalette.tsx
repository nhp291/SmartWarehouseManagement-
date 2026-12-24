import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ArrowRight, Search } from 'lucide-react'
import { cn } from 'cn'
import { NAV_GROUPS } from '@/app/navigation'
import { useAuthStore } from '@/stores/auth.store'

interface CommandPaletteProps {
  open: boolean
  onOpenChange: (open: boolean) => void
}

export function CommandPalette({ open, onOpenChange }: CommandPaletteProps) {
  const navigate = useNavigate()
  const user = useAuthStore((s) => s.user)
  const hasAnyPermission = useAuthStore((s) => s.hasAnyPermission)
  const [query, setQuery] = useState('')
  const [activeIdx, setActiveIdx] = useState(0)

  const permittedItems = useMemo(() => {
    return NAV_GROUPS.flatMap((group) =>
      group.items
        .filter((item) => !item.permissions || hasAnyPermission(item.permissions))
        .map((item) => ({ ...item, groupTitle: group.title })),
    )
  }, [hasAnyPermission, user])

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase()
    if (!q) return permittedItems
    return permittedItems.filter(
      (item) =>
        item.label.toLowerCase().includes(q) ||
        item.groupTitle.toLowerCase().includes(q) ||
        item.path.toLowerCase().includes(q),
    )
  }, [permittedItems, query])

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault()
        onOpenChange(!open)
      }
      if (open && e.key === 'Escape') {
        e.preventDefault()
        onOpenChange(false)
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [open, onOpenChange])

  if (!open) return null

  const safeIdx = filtered.length > 0 ? Math.min(activeIdx, filtered.length - 1) : 0

  const selectItem = (path: string) => {
    onOpenChange(false)
    setQuery('')
    setActiveIdx(0)
    navigate(path)
  }

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center px-4 pt-[12vh]">
      <div
        className="fixed inset-0 bg-slate-950/60 backdrop-blur-xs"
        onClick={() => onOpenChange(false)}
      />
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Điều hướng nhanh"
        className="relative z-10 w-full max-w-lg overflow-hidden rounded-2xl border border-border/80 bg-popover text-popover-foreground shadow-2xl animate-in fade-in-0 zoom-in-95 duration-150"
      >
        <div className="flex items-center gap-2.5 border-b px-4 py-3">
          <Search className="size-4 shrink-0 text-muted-foreground" />
          <input
            autoFocus
            value={query}
            onChange={(e) => {
              setQuery(e.target.value)
              setActiveIdx(0)
            }}
            onKeyDown={(e) => {
              if (e.key === 'ArrowDown' && filtered.length > 0) {
                e.preventDefault()
                setActiveIdx((prev) => (prev + 1) % filtered.length)
              } else if (e.key === 'ArrowUp' && filtered.length > 0) {
                e.preventDefault()
                setActiveIdx((prev) => (prev - 1 + filtered.length) % filtered.length)
              } else if (e.key === 'Enter' && filtered[safeIdx]) {
                e.preventDefault()
                selectItem(filtered[safeIdx].path)
              }
            }}
            placeholder="Tìm nhanh phân hệ (VD: Tồn kho, Đơn mua, AI, Người dùng)..."
            className="flex-1 bg-transparent text-sm outline-none placeholder:text-muted-foreground"
          />
          <kbd className="rounded border bg-muted px-1.5 py-0.5 text-[10px] font-medium text-muted-foreground">
            ESC
          </kbd>
        </div>

        <div className="max-h-80 overflow-y-auto p-2">
          {filtered.length === 0 ? (
            <p className="py-8 text-center text-xs text-muted-foreground">
              Không tìm thấy phân hệ phù hợp.
            </p>
          ) : (
            <div className="space-y-1">
              {filtered.map((item, idx) => {
                const Icon = item.icon
                const active = idx === safeIdx
                return (
                  <button
                    key={item.path}
                    type="button"
                    onMouseEnter={() => setActiveIdx(idx)}
                    onClick={() => selectItem(item.path)}
                    className={cn(
                      'flex w-full items-center justify-between gap-3 rounded-xl px-3 py-2 text-left text-sm transition-colors',
                      active
                        ? 'bg-primary/10 text-primary'
                        : 'text-foreground hover:bg-muted/70',
                    )}
                  >
                    <div className="flex items-center gap-2.5 min-w-0">
                      <div
                        className={cn(
                          'flex size-7 shrink-0 items-center justify-center rounded-lg border',
                          active
                            ? 'border-primary/30 bg-primary/15 text-primary'
                            : 'border-border/60 bg-muted/40 text-muted-foreground',
                        )}
                      >
                        <Icon className="size-3.5" />
                      </div>
                      <div className="min-w-0">
                        <p className="truncate font-medium">{item.label}</p>
                        <p className="truncate text-[11px] text-muted-foreground">
                          {item.groupTitle}
                        </p>
                      </div>
                    </div>
                    <ArrowRight
                      className={cn(
                        'size-3.5 shrink-0 transition-opacity',
                        active ? 'opacity-100' : 'opacity-0',
                      )}
                    />
                  </button>
                )
              })}
            </div>
          )}
        </div>

        <div className="flex items-center justify-between border-t bg-muted/30 px-4 py-2 text-[11px] text-muted-foreground">
          <span>↑↓ chọn · Enter đi tới</span>
          <span className="font-mono">{filtered.length} phân hệ khả dụng</span>
        </div>
      </div>
    </div>
  )
}
