import { Link, NavLink } from 'react-router-dom'
import { ChevronLeft, ChevronRight, X } from 'lucide-react'
import { cn } from 'cn'
import { NAV_GROUPS } from '@/app/navigation'
import { Button } from '@/components/ui/button'
import { useAuthStore } from '@/stores/auth.store'
import { useUiStore } from '@/stores/ui.store'

function BrandEmblem() {
  return (
    <div className="relative flex size-9 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-primary via-primary to-info text-white shadow-[0_0_20px_-4px_var(--color-primary)]">
      <svg
        viewBox="0 0 24 24"
        fill="none"
        className="size-5"
        stroke="currentColor"
        strokeWidth="1.9"
        strokeLinecap="round"
        strokeLinejoin="round"
      >
        <path d="M12 2.5 20.5 7.2v9.6L12 21.5 3.5 16.8V7.2L12 2.5Z" />
        <path d="M12 12v9.5" />
        <path d="m20.5 7.2-8.5 4.8-8.5-4.8" />
        <circle cx="12" cy="7.2" r="1.2" fill="currentColor" stroke="none" />
      </svg>
    </div>
  )
}

export function Sidebar() {
  const collapsed = useUiStore((s) => s.sidebarCollapsed)
  const mobileOpen = useUiStore((s) => s.mobileSidebarOpen)
  const toggleCollapsed = useUiStore((s) => s.toggleSidebarCollapsed)
  const setMobileOpen = useUiStore((s) => s.setMobileSidebarOpen)
  const hasAnyPermission = useAuthStore((s) => s.hasAnyPermission)
  const user = useAuthStore((s) => s.user)

  const visibleGroups = NAV_GROUPS.map((group) => ({
    ...group,
    items: group.items.filter(
      (item) => !item.permissions || hasAnyPermission(item.permissions),
    ),
  })).filter((group) => group.items.length > 0)

  const initials = (user?.fullName || user?.username || 'U')
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() ?? '')
    .join('')

  const renderContent = (isMobile: boolean) => (
    <div className="relative flex h-full flex-col overflow-hidden bg-sidebar text-sidebar-foreground">
      {/* Subtle architectural top glow */}
      <div className="pointer-events-none absolute -top-20 -left-16 size-56 rounded-full bg-primary/15 blur-3xl" />

      <div
        className={cn(
          'relative flex h-14 shrink-0 items-center border-b border-sidebar-border px-3',
          collapsed && !isMobile ? 'justify-center' : 'justify-between',
        )}
      >
        <Link
          to="/dashboard"
          className="flex items-center gap-2.5 overflow-hidden outline-none"
        >
          <BrandEmblem />
          {(!collapsed || isMobile) && (
            <div className="flex flex-col leading-tight">
              <div className="flex items-center gap-1.5">
                <span className="font-heading text-sm font-bold tracking-tight text-white">
                  ISCMS
                </span>
                <span className="rounded bg-white/10 px-1 py-0.5 font-mono text-[9px] font-semibold tracking-wider text-white/80">
                  ERP
                </span>
              </div>
              <span className="text-[11px] text-sidebar-foreground/60">
                Supply Chain Control
              </span>
            </div>
          )}
        </Link>

        {isMobile ? (
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Đóng menu"
            onClick={() => setMobileOpen(false)}
            className="text-sidebar-foreground/75 hover:bg-white/10 hover:text-white"
          >
            <X className="size-4" />
          </Button>
        ) : (
          <Button
            variant="ghost"
            size="icon-xs"
            aria-label={collapsed ? 'Mở rộng sidebar' : 'Thu gọn sidebar'}
            onClick={toggleCollapsed}
            className={cn(
              'text-sidebar-foreground/65 hover:bg-white/10 hover:text-white',
              collapsed && 'hidden',
            )}
          >
            <ChevronLeft className="size-4" />
          </Button>
        )}
      </div>

      <nav className="relative flex-1 space-y-5 overflow-y-auto px-2.5 py-4">
        {visibleGroups.map((group) => (
          <div key={group.title} className="space-y-1">
            {(!collapsed || isMobile) && (
              <p className="px-2.5 pb-0.5 text-[10px] font-semibold tracking-[0.12em] text-sidebar-foreground/45 uppercase">
                {group.title}
              </p>
            )}
            <div className="space-y-0.5">
              {group.items.map((item) => {
                const Icon = item.icon
                return (
                  <NavLink
                    key={item.path}
                    to={item.path}
                    title={collapsed && !isMobile ? item.label : undefined}
                    onClick={() => {
                      if (isMobile) setMobileOpen(false)
                    }}
                    className={({ isActive }) =>
                      cn(
                        'group relative flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-[13px] font-medium transition-all',
                        collapsed && !isMobile && 'justify-center px-2',
                        isActive
                          ? 'bg-gradient-to-r from-primary/25 via-primary/15 to-transparent text-white ring-1 ring-primary/35 shadow-xs'
                          : 'text-sidebar-foreground/75 hover:bg-white/[0.06] hover:text-white',
                      )
                    }
                  >
                    {({ isActive }) => (
                      <>
                        {isActive && (!collapsed || isMobile) && (
                          <span className="absolute top-1.5 bottom-1.5 left-0 w-0.5 rounded-r bg-primary shadow-[0_0_8px_var(--color-primary)]" />
                        )}
                        <Icon
                          className={cn(
                            'size-4 shrink-0 transition-colors',
                            isActive
                              ? 'text-primary'
                              : 'text-sidebar-foreground/60 group-hover:text-white',
                          )}
                        />
                        {(!collapsed || isMobile) && (
                          <span className="truncate">{item.label}</span>
                        )}
                      </>
                    )}
                  </NavLink>
                )
              })}
            </div>
          </div>
        ))}
      </nav>

      {!isMobile && collapsed ? (
        <div className="flex justify-center border-t border-sidebar-border p-2">
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Mở rộng sidebar"
            onClick={toggleCollapsed}
            className="text-sidebar-foreground/70 hover:bg-white/10 hover:text-white"
          >
            <ChevronRight className="size-4" />
          </Button>
        </div>
      ) : (
        <div className="border-t border-sidebar-border p-2.5">
          <Link
            to="/profile"
            onClick={() => {
              if (isMobile) setMobileOpen(false)
            }}
            className="flex items-center gap-2.5 rounded-xl border border-white/[0.08] bg-white/[0.04] px-2.5 py-2 transition-colors hover:bg-white/[0.08]"
          >
            <div className="relative flex size-8 shrink-0 items-center justify-center rounded-lg bg-primary/20 text-xs font-bold text-white ring-1 ring-primary/40">
              {initials}
              <span className="absolute -right-0.5 -bottom-0.5 size-2 rounded-full bg-success ring-2 ring-sidebar" />
            </div>
            <div className="min-w-0 flex-1 leading-tight">
              <p className="truncate text-xs font-semibold text-white">
                {user?.fullName ?? user?.username}
              </p>
              <p className="truncate font-mono text-[10px] text-sidebar-foreground/60">
                {user?.roles[0] ?? 'OPERATOR'}
              </p>
            </div>
          </Link>
        </div>
      )}
    </div>
  )

  return (
    <>
      <aside
        className={cn(
          'hidden shrink-0 border-r border-sidebar-border transition-[width] duration-200 lg:block',
          collapsed ? 'w-[72px]' : 'w-64',
        )}
      >
        <div className="sticky top-0 h-screen">{renderContent(false)}</div>
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div
            className="fixed inset-0 bg-slate-950/60 backdrop-blur-xs"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-10 h-full w-72 max-w-[85vw] border-r border-sidebar-border shadow-2xl">
            {renderContent(true)}
          </aside>
        </div>
      )}
    </>
  )
}
