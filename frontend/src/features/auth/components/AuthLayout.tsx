import type { ReactNode } from 'react'
import { Moon, ShieldCheck, Sun, Truck } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { useUiStore } from '@/stores/ui.store'

interface AuthLayoutProps {
  title: string
  subtitle: string
  children: ReactNode
}

export function AuthLayout({ title, subtitle, children }: AuthLayoutProps) {
  const theme = useUiStore((s) => s.theme)
  const setTheme = useUiStore((s) => s.setTheme)

  return (
    <div className="relative grid min-h-screen lg:grid-cols-2">
      <div className="hidden flex-col justify-between bg-slate-950 p-10 text-slate-100 lg:flex">
        <div className="flex items-center gap-3">
          <div className="flex size-10 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-sm">
            <Truck className="size-5" />
          </div>
          <div>
            <p className="font-heading text-lg font-semibold tracking-tight">ISCMS</p>
            <p className="text-xs text-slate-400">
              Intelligent Supply Chain Management System
            </p>
          </div>
        </div>

        <div className="max-w-md space-y-4">
          <div className="inline-flex items-center gap-2 rounded-full border border-slate-800 bg-slate-900/80 px-3 py-1 text-xs text-slate-300">
            <ShieldCheck className="size-3.5 text-emerald-400" />
            <span>RBAC · Warehouse Scope · Real-time Inventory Ledger</span>
          </div>
          <h1 className="font-heading text-3xl leading-tight font-semibold tracking-tight text-white">
            Vận hành chuỗi cung ứng tập trung, chính xác từng biến động tồn kho.
          </h1>
          <p className="text-sm leading-relaxed text-slate-400">
            Quản lý đồng bộ đơn mua, nhập xuất kho, kiểm kê, điều chuyển đa kho và dự báo nhu cầu AI trên một nền tảng thống nhất.
          </p>
        </div>

        <p className="text-xs text-slate-500">
          ISCMS Enterprise Platform · Spring Boot 3.3 + React 19
        </p>
      </div>

      <div className="flex flex-col justify-center bg-background p-6 sm:p-10">
        <div className="absolute top-4 right-4">
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="Chuyển giao diện sáng/tối"
            onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}
          >
            {theme === 'dark' ? (
              <Sun className="size-4" />
            ) : (
              <Moon className="size-4" />
            )}
          </Button>
        </div>

        <div className="mx-auto w-full max-w-md space-y-6">
          <div className="flex items-center gap-2.5 lg:hidden">
            <div className="flex size-9 items-center justify-center rounded-lg bg-primary text-primary-foreground">
              <Truck className="size-4" />
            </div>
            <span className="font-heading text-base font-semibold">ISCMS</span>
          </div>

          <div className="space-y-1.5">
            <h2 className="font-heading text-2xl font-semibold tracking-tight">
              {title}
            </h2>
            <p className="text-sm text-muted-foreground">{subtitle}</p>
          </div>

          {children}
        </div>
      </div>
    </div>
  )
}
