import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router-dom'
import {
  Activity,
  Bell,
  LogOut,
  Menu,
  Moon,
  Settings,
  Sun,
  User,
} from 'lucide-react'
import { toast } from 'sonner'
import { cn } from 'cn'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { logoutApi } from '@/features/auth/api/auth.api'
import { apiClient, fetchEcosystemHealth } from '@/lib/api'
import { PERMISSIONS } from '@/lib/permissions'
import { useAuthStore } from '@/stores/auth.store'
import { useUiStore } from '@/stores/ui.store'
import type { ApiResponse } from '@/types/api'
import { Breadcrumb } from './Breadcrumb'

export function Header() {
  const navigate = useNavigate()
  const [logoutOpen, setLogoutOpen] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)

  const user = useAuthStore((s) => s.user)
  const refreshToken = useAuthStore((s) => s.refreshToken)
  const clearSession = useAuthStore((s) => s.clearSession)
  const hasPermission = useAuthStore((s) => s.hasPermission)

  const theme = useUiStore((s) => s.theme)
  const setTheme = useUiStore((s) => s.setTheme)
  const setMobileSidebarOpen = useUiStore((s) => s.setMobileSidebarOpen)

  const canReadNotifications = hasPermission(PERMISSIONS.NOTIFICATION_READ)

  const { data: unreadCount = 0 } = useQuery({
    queryKey: ['notifications', 'unread-count'],
    queryFn: async () => {
      const res = await apiClient.get<ApiResponse<{ unreadCount: number }>>(
        '/notifications/unread-count',
      )
      return res.data.data.unreadCount
    },
    enabled: canReadNotifications,
    refetchInterval: 60000,
    retry: false,
  })

  const { data: health } = useQuery({
    queryKey: ['system', 'health-ecosystem'],
    queryFn: fetchEcosystemHealth,
    refetchInterval: 60000,
    retry: false,
  })

  const handleToggleTheme = () => {
    setTheme(theme === 'dark' ? 'light' : 'dark')
  }

  const handleLogout = async () => {
    setLoggingOut(true)
    try {
      if (refreshToken) {
        await logoutApi(refreshToken)
      }
    } catch {
      // Clear local session even if token already expired/revoked
    } finally {
      clearSession()
      setLoggingOut(false)
      setLogoutOpen(false)
      toast.success('Đã đăng xuất an toàn')
      navigate('/login', { replace: true })
    }
  }

  const primaryRole = user?.roles[0] ?? 'USER'
  const initials = (user?.fullName || user?.username || 'U')
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? '')
    .join('')

  const systemHealthy = health?.status === 'UP'

  return (
    <>
      <header className="sticky top-0 z-30 flex h-14 shrink-0 items-center justify-between gap-3 border-b bg-background/95 px-4 backdrop-blur-xs sm:px-6">
        <div className="flex items-center gap-3 min-w-0">
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Mở menu điều hướng"
            onClick={() => setMobileSidebarOpen(true)}
            className="lg:hidden"
          >
            <Menu className="size-4" />
          </Button>
          <Breadcrumb />
        </div>

        <div className="flex items-center gap-1.5 sm:gap-2">
          <div
            title={
              health
                ? `Backend: ${health.status} | DB: ${health.database.status} | AI: ${health.aiService.status}`
                : 'Đang kiểm tra kết nối hệ thống'
            }
            className="hidden items-center gap-1.5 rounded-full border bg-muted/40 px-2.5 py-1 text-xs text-muted-foreground md:flex"
          >
            <Activity
              className={cn(
                'size-3.5',
                health
                  ? systemHealthy
                    ? 'text-success'
                    : 'text-warning'
                  : 'text-muted-foreground',
              )}
            />
            <span>{health ? (systemHealthy ? 'API Online' : 'Degraded') : 'Checking...'}</span>
          </div>

          {canReadNotifications && (
            <Button
              variant="ghost"
              size="icon-sm"
              aria-label="Thông báo"
              className="relative"
              onClick={() => navigate('/notifications')}
            >
              <Bell className="size-4" />
              {unreadCount > 0 && (
                <span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] font-semibold text-white tabular-nums">
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </Button>
          )}

          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Chuyển giao diện sáng/tối"
            onClick={handleToggleTheme}
          >
            {theme === 'dark' ? (
              <Sun className="size-4" />
            ) : (
              <Moon className="size-4" />
            )}
          </Button>

          <DropdownMenu>
            <DropdownMenuTrigger className="flex items-center gap-2 rounded-lg border bg-card px-2 py-1 text-left transition-colors hover:bg-muted outline-none">
              <div className="flex size-7 items-center justify-center rounded-md bg-primary/10 text-xs font-semibold text-primary">
                {initials}
              </div>
              <div className="hidden flex-col leading-tight sm:flex">
                <span className="max-w-32 truncate text-xs font-semibold text-foreground">
                  {user?.fullName ?? user?.username}
                </span>
                <span className="text-[10px] font-medium text-muted-foreground">
                  {primaryRole}
                </span>
              </div>
            </DropdownMenuTrigger>
            <DropdownMenuContent className="w-56">
              <DropdownMenuLabel>
                <p className="truncate text-sm font-semibold text-foreground">
                  {user?.fullName}
                </p>
                <p className="truncate text-xs font-normal text-muted-foreground">
                  {user?.email}
                </p>
              </DropdownMenuLabel>
              <DropdownMenuSeparator />
              <DropdownMenuItem onClick={() => navigate('/profile')}>
                <User className="size-4 text-muted-foreground" />
                Hồ sơ cá nhân
              </DropdownMenuItem>
              <DropdownMenuItem
                render={<Link to="/profile" />}
              >
                <Settings className="size-4 text-muted-foreground" />
                Đổi mật khẩu & Phiên
              </DropdownMenuItem>
              <DropdownMenuSeparator />
              <DropdownMenuItem
                destructive
                onClick={() => setLogoutOpen(true)}
              >
                <LogOut className="size-4" />
                Đăng xuất
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>
      </header>

      <ConfirmDialog
        open={logoutOpen}
        onOpenChange={setLogoutOpen}
        title="Đăng xuất khỏi ISCMS?"
        description="Phiên đăng nhập hiện tại sẽ bị thu hồi khỏi hệ thống."
        confirmLabel="Đăng xuất"
        destructive
        loading={loggingOut}
        onConfirm={handleLogout}
      />
    </>
  )
}
