import { NavLink } from 'react-router-dom'
import { ChevronLeft, ChevronRight, X } from 'lucide-react'
import { cn } from 'cn'
import { BRAND_ICON, NAV_GROUPS } from '@/app/navigation'
import { Button } from '@/components/ui/button'
import { useAuthStore } from '@/stores/auth.store'
import { useUiStore } from '@/stores/ui.store'

export function Sidebar() {
  const collapsed = useUiStore((s) => s.sidebarCollapsed)
  const mobileOpen = useUiStore((s) => s.mobileSidebarOpen)
  const toggleCollapsed = useUiStore((s) => s.toggleSidebarCollapsed)
  const setMobileOpen = useUiStore((s) => s.setMobileSidebarOpen)
  const hasAnyPermission = useAuthStore((s) => s.hasAnyPermission)

  const BrandIcon = BRAND_ICON

  const visibleGroups = NAV_GROUPS.map((group) => ({
    ...group,
    items: group.items.filter(
      (item) => !item.permissions || hasAnyPermission(item.permissions),
    ),
  })).filter((group) => group.items.length > 0)

  const renderContent = (isMobile: boolean) => (
    <div className="flex h-full flex-col bg-sidebar text-sidebar-foreground">
      <div
        className={cn(
          'flex h-14 shrink-0 items-center border-b border-sidebar-border px-3',
          collapsed && !isMobile ? 'justify-center' : 'justify-between',
        )}
      >
        <div className="flex items-center gap-2.5 overflow-hidden">
          <div className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-sidebar-primary text-sidebar-primary-foreground shadow-xs">
            <BrandIcon className="size-4" />
          </div>
          {(!collapsed || isMobile) && (
            <div className="flex flex-col leading-tight">
              <span className="font-heading text-sm font-semibold tracking-tight">
                ISCMS
              </span>
              <span className="text-[11px] text-muted-foreground">
                Supply Chain ERP
              </span>
            </div>
          )}
        </div>

        {isMobile ? (
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Đóng menu"
            onClick={() => setMobileOpen(false)}
          >
            <X className="size-4" />
          </Button>
        ) : (
          <Button
            variant="ghost"
            size="icon-xs"
            aria-label={collapsed ? 'Mở rộng sidebar' : 'Thu gọn sidebar'}
            onClick={toggleCollapsed}
            className={cn(collapsed && 'hidden')}
          >
            <ChevronLeft className="size-4" />
          </Button>
        )}
      </div>

      <nav className="flex-1 space-y-4 overflow-y-auto px-2.5 py-3">
        {visibleGroups.map((group) => (
          <div key={group.title} className="space-y-1">
            {(!collapsed || isMobile) && (
              <p className="px-2.5 text-[11px] font-semibold tracking-wider text-muted-foreground/80 uppercase">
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
                        'flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-sm font-medium transition-colors',
                        collapsed && !isMobile && 'justify-center px-2',
                        isActive
                          ? 'bg-sidebar-accent text-sidebar-accent-foreground'
                          : 'text-sidebar-foreground/80 hover:bg-muted hover:text-foreground',
                      )
                    }
                  >
                    <Icon className="size-4 shrink-0" />
                    {(!collapsed || isMobile) && (
                      <span className="truncate">{item.label}</span>
                    )}
                  </NavLink>
                )
              })}
            </div>
          </div>
        ))}
      </nav>

      {!isMobile && collapsed && (
        <div className="border-t border-sidebar-border p-2 flex justify-center">
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Mở rộng sidebar"
            onClick={toggleCollapsed}
          >
            <ChevronRight className="size-4" />
          </Button>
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
            className="fixed inset-0 bg-black/50 backdrop-blur-xs"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-10 h-full w-72 max-w-[85vw] border-r border-sidebar-border shadow-xl">
            {renderContent(true)}
          </aside>
        </div>
      )}
    </>
  )
}
