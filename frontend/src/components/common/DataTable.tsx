import type { ReactNode } from 'react'
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  ChevronLeft,
  ChevronRight,
  Search,
} from 'lucide-react'
import { cn } from 'cn'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { EmptyState } from './EmptyState'
import { ErrorState } from './ErrorState'
import { TableSkeleton } from './LoadingSkeleton'

export interface DataTableColumn<T> {
  key: string
  header: string
  sortable?: boolean
  sortField?: string
  className?: string
  render: (row: T) => ReactNode
}

export interface DataTableSort {
  field: string
  direction: 'asc' | 'desc'
}

interface DataTableProps<T> {
  columns: readonly DataTableColumn<T>[]
  rows: readonly T[]
  getRowId: (row: T) => string | number
  isLoading?: boolean
  errorMessage?: string | null
  errorCode?: string
  onRetry?: () => void
  searchValue?: string
  onSearchChange?: (value: string) => void
  searchPlaceholder?: string
  filterSlot?: ReactNode
  sort?: DataTableSort | null
  onSortChange?: (sort: DataTableSort) => void
  page?: number
  size?: number
  totalElements?: number
  totalPages?: number
  onPageChange?: (page: number) => void
  emptyTitle?: string
  emptyDescription?: string
  emptyAction?: ReactNode
}

export function DataTable<T>({
  columns,
  rows,
  getRowId,
  isLoading = false,
  errorMessage,
  errorCode,
  onRetry,
  searchValue,
  onSearchChange,
  searchPlaceholder = 'Tìm kiếm...',
  filterSlot,
  sort,
  onSortChange,
  page = 0,
  size = 20,
  totalElements = rows.length,
  totalPages = 1,
  onPageChange,
  emptyTitle = 'Không có dữ liệu',
  emptyDescription = 'Thử thay đổi bộ lọc hoặc tạo mới bản ghi.',
  emptyAction,
}: DataTableProps<T>) {
  if (isLoading) {
    return <TableSkeleton columns={Math.max(columns.length, 4)} />
  }

  if (errorMessage) {
    return (
      <ErrorState
        message={errorMessage}
        code={errorCode}
        onRetry={onRetry}
      />
    )
  }

  const handleSortClick = (col: DataTableColumn<T>) => {
    if (!col.sortable || !onSortChange) return
    const field = col.sortField ?? col.key
    const nextDir: 'asc' | 'desc' =
      sort?.field === field && sort.direction === 'asc' ? 'desc' : 'asc'
    onSortChange({ field, direction: nextDir })
  }

  const startItem = totalElements === 0 ? 0 : page * size + 1
  const endItem = Math.min((page + 1) * size, totalElements)

  return (
    <div className="space-y-3">
      {(onSearchChange || filterSlot) && (
        <div className="flex flex-col gap-2.5 rounded-2xl border border-border/80 bg-card p-3 shadow-[0_1px_2px_rgba(15,23,42,0.03)] sm:flex-row sm:items-center sm:justify-between dark:border-white/[0.08] dark:shadow-none">
          {onSearchChange && (
            <div className="relative w-full sm:max-w-xs">
              <Search className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
              <Input
                value={searchValue ?? ''}
                onChange={(e) => onSearchChange(e.target.value)}
                placeholder={searchPlaceholder}
                className="bg-muted/35 pl-9 focus-visible:bg-background"
              />
            </div>
          )}
          {filterSlot && (
            <div className="flex flex-wrap items-center gap-2">{filterSlot}</div>
          )}
        </div>
      )}

      {rows.length === 0 ? (
        <EmptyState
          title={emptyTitle}
          description={emptyDescription}
          action={emptyAction}
        />
      ) : (
        <div className="overflow-hidden rounded-2xl border border-border/80 bg-card shadow-[0_1px_2px_rgba(15,23,42,0.03),0_10px_28px_-16px_rgba(15,23,42,0.07)] dark:border-white/[0.08] dark:shadow-none">
          <Table>
            <TableHeader>
              <TableRow className="border-b border-border/70 bg-muted/45 hover:bg-muted/45">
                {columns.map((col) => {
                  const sortField = col.sortField ?? col.key
                  const isActiveSort = sort?.field === sortField
                  return (
                    <TableHead
                      key={col.key}
                      className={cn(
                        'h-10 text-[11px] font-semibold tracking-wider text-muted-foreground uppercase',
                        col.className,
                      )}
                    >
                      {col.sortable && onSortChange ? (
                        <button
                          type="button"
                          onClick={() => handleSortClick(col)}
                          className="inline-flex items-center gap-1 font-semibold text-muted-foreground uppercase transition-colors hover:text-foreground"
                        >
                          <span>{col.header}</span>
                          {isActiveSort ? (
                            sort.direction === 'asc' ? (
                              <ArrowUp className="size-3.5 text-primary" />
                            ) : (
                              <ArrowDown className="size-3.5 text-primary" />
                            )
                          ) : (
                            <ArrowUpDown className="size-3.5 opacity-50" />
                          )}
                        </button>
                      ) : (
                        col.header
                      )}
                    </TableHead>
                  )
                })}
              </TableRow>
            </TableHeader>
            <TableBody>
              {rows.map((row) => (
                <TableRow
                  key={getRowId(row)}
                  className="border-border/60 transition-colors hover:bg-primary/[0.03]"
                >
                  {columns.map((col) => (
                    <TableCell key={col.key} className={cn('py-3', col.className)}>
                      {col.render(row)}
                    </TableCell>
                  ))}
                </TableRow>
              ))}
            </TableBody>
          </Table>

          {onPageChange && (
            <div className="flex flex-col gap-2 border-t border-border/70 bg-muted/25 px-4 py-2.5 text-xs text-muted-foreground sm:flex-row sm:items-center sm:justify-between">
              <span className="tabular-nums">
                Hiển thị <strong className="font-semibold text-foreground">{startItem}–{endItem}</strong> trên tổng <strong className="font-semibold text-foreground">{totalElements}</strong> bản ghi
              </span>
              <div className="flex items-center gap-1.5">
                <Button
                  variant="outline"
                  size="xs"
                  disabled={page <= 0}
                  onClick={() => onPageChange(page - 1)}
                >
                  <ChevronLeft className="size-3.5" />
                  Trước
                </Button>
                <span className="rounded-md bg-background px-2.5 py-1 text-[11px] font-semibold text-foreground ring-1 ring-border tabular-nums">
                  {page + 1} / {Math.max(totalPages, 1)}
                </span>
                <Button
                  variant="outline"
                  size="xs"
                  disabled={page + 1 >= totalPages}
                  onClick={() => onPageChange(page + 1)}
                >
                  Sau
                  <ChevronRight className="size-3.5" />
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
