import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router-dom'
import {
  Bell,
  LogOut,
  Menu,
  Moon,
  Search,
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
import { CommandPalette } from './CommandPalette'

export function Header() {
  const navigate = useNavigate()
  const [logoutOpen, setLogoutOpen] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)
  const [commandOpen, setCommandOpen] = useState(false)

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
  const dbHealthy = health?.database.status === 'UP'
  const aiHealthy = health?.aiService.status === 'UP'

  return (
    <>
      <header className="sticky top-0 z-30 flex h-14 shrink-0 items-center justify-between gap-3 border-b border-border/70 bg-background/80 px-4 backdrop-blur-md sm:px-6">
        <div className="flex min-w-0 items-center gap-3">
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
          <button
            type="button"
            onClick={() => setCommandOpen(true)}
            className="hidden h-8 items-center gap-2 rounded-lg border border-border/80 bg-card/80 px-2.5 text-xs text-muted-foreground shadow-2xs transition-colors hover:border-primary/40 hover:text-foreground sm:inline-flex"
          >
            <Search className="size-3.5" />
            <span>Tìm nhanh...</span>
            <kbd className="rounded border bg-muted px-1.5 py-0.5 font-mono text-[10px] font-medium">
              Ctrl K
            </kbd>
          </button>

          <div
            title={
              health
                ? `API: ${health.status} | MySQL: ${health.database.status} | AI: ${health.aiService.status}`
                : 'Đang kiểm tra kết nối hệ thống'
            }
            className="hidden items-center gap-2 rounded-full border border-border/80 bg-card/70 px-2.5 py-1 text-[11px] font-medium text-muted-foreground md:flex"
          >
            <span
              className={cn(
                'size-2 rounded-full',
                !health
                  ? 'bg-muted-foreground/50'
                  : systemHealthy
                    ? 'bg-success shadow-[0_0_8px_var(--color-success)]'
                    : 'bg-warning shadow-[0_0_8px_var(--color-warning)]',
              )}
            />
            <span>{health ? (systemHealthy ? 'Core UP' : 'Degraded') : 'Syncing'}</span>
            {health && (
              <span className="border-l border-border/70 pl-1.5 font-mono text-[10px] text-muted-foreground/80">
                DB:{dbHealthy ? 'OK' : '!'} · AI:{aiHealthy ? 'OK' : '!'}
              </span>
            )}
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
                <span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] font-semibold text-white tabular-nums shadow-xs">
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
            <DropdownMenuTrigger className="flex items-center gap-2 rounded-xl border border-border/80 bg-card px-2 py-1 text-left shadow-2xs transition-colors hover:bg-muted/70 outline-none">
              <div className="flex size-7 items-center justify-center rounded-lg bg-gradient-to-br from-primary/20 to-info/20 text-xs font-bold text-primary">
                {initials}
              </div>
              <div className="hidden flex-col leading-tight sm:flex">
                <span className="max-w-32 truncate text-xs font-semibold text-foreground">
                  {user?.fullName ?? user?.username}
                </span>
                <span className="font-mono text-[10px] font-medium text-muted-foreground">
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
              <DropdownMenuItem render={<Link to="/profile" />}>
                <Settings className="size-4 text-muted-foreground" />
                Đổi mật khẩu & Phiên
              </DropdownMenuItem>
              <DropdownMenuSeparator />
              <DropdownMenuItem destructive onClick={() => setLogoutOpen(true)}>
                <LogOut className="size-4" />
                Đăng xuất
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>
      </header>

      <CommandPalette open={commandOpen} onOpenChange={setCommandOpen} />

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
