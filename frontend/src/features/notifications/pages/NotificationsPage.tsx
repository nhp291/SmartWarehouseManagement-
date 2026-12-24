import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Bell, Check, CheckCheck, ChevronLeft, ChevronRight, Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { cn } from 'cn'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { EmptyState } from '@/components/common/EmptyState'
import { ErrorState } from '@/components/common/ErrorState'
import { TableSkeleton } from '@/components/common/LoadingSkeleton'
import { PageHeader } from '@/components/common/PageHeader'
import { PermissionGate } from '@/components/common/PermissionGate'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Button } from '@/components/ui/button'
import { formatDateTime } from '@/design-system/tokens'
import {
  hideNotificationApi,
  listNotificationsApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
  type NotificationItem,
} from '@/features/notifications/api/notifications.api'
import { normalizeApiError } from '@/lib/axios'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'

export function NotificationsPage() {
  const queryClient = useQueryClient()
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const canManage = hasPermission(PERMISSIONS.NOTIFICATION_MANAGE)

  const [unreadOnly, setUnreadOnly] = useState(false)
  const [page, setPage] = useState(0)
  const [hideTarget, setHideTarget] = useState<NotificationItem | null>(null)

  const notificationsQuery = useQuery({
    queryKey: ['notifications', 'list', { unreadOnly, page }],
    queryFn: () => listNotificationsApi({ unreadOnly, page, size: 15 }),
  })

  const refreshNotifications = () => {
    void queryClient.invalidateQueries({ queryKey: ['notifications'] })
  }

  const markReadMutation = useMutation({
    mutationFn: markNotificationReadApi,
    onSuccess: refreshNotifications,
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const markAllMutation = useMutation({
    mutationFn: markAllNotificationsReadApi,
    onSuccess: (res) => {
      toast.success(`Đã đánh dấu đã đọc ${res.updated} thông báo`)
      refreshNotifications()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const hideMutation = useMutation({
    mutationFn: hideNotificationApi,
    onSuccess: () => {
      toast.success('Đã ẩn thông báo')
      setHideTarget(null)
      refreshNotifications()
    },
    onError: (err) => toast.error(normalizeApiError(err).message),
  })

  const data = notificationsQuery.data
  const errObj = notificationsQuery.error ? normalizeApiError(notificationsQuery.error) : null

  return (
    <div className="space-y-6">
      <PageHeader
        title="Trung tâm thông báo"
        description="Cảnh báo tồn kho thấp, yêu cầu phê duyệt đơn mua/bán, điều chỉnh và xác nhận nhập xuất."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <div className="inline-flex rounded-lg border bg-card p-0.5">
              <button
                type="button"
                onClick={() => {
                  setUnreadOnly(false)
                  setPage(0)
                }}
                className={cn(
                  'rounded-md px-3 py-1 text-xs font-medium transition-colors',
                  !unreadOnly
                    ? 'bg-primary text-primary-foreground'
                    : 'text-muted-foreground hover:text-foreground',
                )}
              >
                Tất cả
              </button>
              <button
                type="button"
                onClick={() => {
                  setUnreadOnly(true)
                  setPage(0)
                }}
                className={cn(
                  'rounded-md px-3 py-1 text-xs font-medium transition-colors',
                  unreadOnly
                    ? 'bg-primary text-primary-foreground'
                    : 'text-muted-foreground hover:text-foreground',
                )}
              >
                Chưa đọc
              </button>
            </div>

            <PermissionGate permission={PERMISSIONS.NOTIFICATION_MANAGE}>
              <Button
                variant="outline"
                size="sm"
                disabled={markAllMutation.isPending}
                onClick={() => markAllMutation.mutate()}
              >
                <CheckCheck className="size-4" />
                Đọc tất cả
              </Button>
            </PermissionGate>
          </div>
        }
      />

      {notificationsQuery.isLoading ? (
        <TableSkeleton rows={5} columns={3} />
      ) : errObj ? (
        <ErrorState
          message={errObj.message}
          code={errObj.code}
          onRetry={() => void notificationsQuery.refetch()}
        />
      ) : !data || data.items.length === 0 ? (
        <EmptyState
          icon={<Bell className="size-5" />}
          title={unreadOnly ? 'Không còn thông báo chưa đọc' : 'Chưa có thông báo nào'}
          description="Mọi cập nhật nghiệp vụ gửi đến vai trò của bạn sẽ hiển thị tại đây."
        />
      ) : (
        <div className="space-y-3">
          <div className="divide-y rounded-xl border bg-card shadow-xs">
            {data.items.map((item) => (
              <div
                key={item.id}
                className={cn(
                  'flex flex-col gap-3 p-4 transition-colors sm:flex-row sm:items-start sm:justify-between',
                  !item.read && 'bg-primary/[0.03]',
                )}
              >
                <div className="min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    {!item.read && (
                      <span className="size-2 rounded-full bg-primary" title="Chưa đọc" />
                    )}
                    <h3 className="text-sm font-semibold text-foreground">{item.title}</h3>
                    <StatusBadge status={item.module} tone="info" />
                    {item.referenceType && item.referenceId && (
                      <span className="font-mono text-[11px] text-muted-foreground">
                        {item.referenceType} #{item.referenceId}
                      </span>
                    )}
                  </div>
                  <p className="text-sm text-muted-foreground">{item.message}</p>
                  <p className="text-xs text-muted-foreground/80 tabular-nums">
                    {formatDateTime(item.createdAt)}
                    {item.readAt ? ` · Đã đọc lúc ${formatDateTime(item.readAt)}` : ''}
                  </p>
                </div>

                {canManage && (
                  <div className="flex shrink-0 items-center gap-1.5">
                    {!item.read && (
                      <Button
                        variant="outline"
                        size="xs"
                        disabled={markReadMutation.isPending}
                        onClick={() => markReadMutation.mutate(item.id)}
                      >
                        <Check className="size-3.5" />
                        Đánh dấu đã đọc
                      </Button>
                    )}
                    <Button
                      variant="ghost"
                      size="icon-xs"
                      aria-label="Ẩn thông báo"
                      onClick={() => setHideTarget(item)}
                    >
                      <Trash2 className="size-3.5 text-muted-foreground hover:text-destructive" />
                    </Button>
                  </div>
                )}
              </div>
            ))}
          </div>

          <div className="flex items-center justify-between text-xs text-muted-foreground">
            <span className="tabular-nums">Tổng {data.totalElements} thông báo</span>
            <div className="flex items-center gap-1.5">
              <Button
                variant="outline"
                size="xs"
                disabled={page <= 0}
                onClick={() => setPage((p) => p - 1)}
              >
                <ChevronLeft className="size-3.5" />
                Trước
              </Button>
              <span className="px-2 font-medium text-foreground tabular-nums">
                Trang {data.page + 1} / {Math.max(data.totalPages, 1)}
              </span>
              <Button
                variant="outline"
                size="xs"
                disabled={data.page + 1 >= data.totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Sau
                <ChevronRight className="size-3.5" />
              </Button>
            </div>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={Boolean(hideTarget)}
        onOpenChange={(open) => !open && setHideTarget(null)}
        title="Ẩn thông báo này?"
        description="Thông báo sẽ bị ẩn khỏi danh sách của bạn."
        confirmLabel="Ẩn thông báo"
        destructive
        loading={hideMutation.isPending}
        onConfirm={() => {
          if (hideTarget) hideMutation.mutate(hideTarget.id)
        }}
      />
    </div>
  )
}
