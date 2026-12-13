import type { ReactNode } from 'react'
import { ArrowRight, Boxes, Cpu, Lock, Moon, ShieldCheck, Sun } from 'lucide-react'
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
    <div className="relative grid min-h-screen lg:grid-cols-12">
      <div className="relative hidden flex-col justify-between overflow-hidden bg-[#090f1e] bg-tech-grid p-10 text-slate-100 lg:col-span-6 lg:flex xl:col-span-7">
        {/* Ambient spotlights */}
        <div className="pointer-events-none absolute -top-28 -left-24 size-[420px] rounded-full bg-primary/25 blur-3xl" />
        <div className="pointer-events-none absolute right-0 -bottom-24 size-[360px] rounded-full bg-emerald-500/15 blur-3xl" />

        <div className="relative flex items-center gap-3">
          <div className="flex size-10 items-center justify-center rounded-xl bg-gradient-to-br from-primary via-primary to-info text-white shadow-[0_0_24px_-4px_var(--color-primary)]">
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
            </svg>
          </div>
          <div>
            <div className="flex items-center gap-2">
              <p className="font-heading text-lg font-bold tracking-tight text-white">ISCMS</p>
              <span className="rounded-md border border-white/15 bg-white/5 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-blue-300">
                COMMAND CENTER
              </span>
            </div>
            <p className="text-xs text-slate-400">
              Intelligent Supply Chain Management System
            </p>
          </div>
        </div>

        <div className="relative my-auto max-w-xl space-y-6 py-8">
          <div className="inline-flex items-center gap-2 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 text-xs font-medium text-emerald-300">
            <ShieldCheck className="size-3.5" />
            <span>RBAC 7 Roles · Maker-Checker · Atomic Inventory Ledger</span>
          </div>

          <h1 className="font-heading text-3xl leading-[1.18] font-bold tracking-tight text-white xl:text-4xl">
            Điều hành chuỗi cung ứng tập trung, kiểm soát từng biến động tồn kho.
          </h1>
          <p className="text-sm leading-relaxed text-slate-300/85">
            Kết nối liền mạch quy trình mua hàng, nhập xuất kho đa chi nhánh, kiểm kê điều chuyển và phân tích dự báo nhu cầu AI trên một giao diện thống nhất.
          </p>

          {/* Architectural Pipeline Visual Card */}
          <div className="rounded-2xl border border-white/10 bg-white/[0.04] p-5 backdrop-blur-md">
            <div className="mb-3 flex items-center justify-between text-[11px] font-medium tracking-wider text-slate-400 uppercase">
              <span>Operational Core Pipeline</span>
              <span className="font-mono text-emerald-400">Transactional Integrity</span>
            </div>
            <div className="grid grid-cols-3 gap-2.5">
              <div className="rounded-xl border border-white/10 bg-slate-900/70 p-3">
                <div className="mb-1.5 flex items-center justify-between">
                  <Boxes className="size-4 text-blue-400" />
                  <ArrowRight className="size-3 text-slate-500" />
                </div>
                <p className="text-xs font-semibold text-white">Inbound / Outbound</p>
                <p className="mt-0.5 text-[11px] text-slate-400">PO → GR & SO → GI</p>
              </div>
              <div className="rounded-xl border border-white/10 bg-slate-900/70 p-3">
                <div className="mb-1.5 flex items-center justify-between">
                  <Lock className="size-4 text-emerald-400" />
                  <ArrowRight className="size-3 text-slate-500" />
                </div>
                <p className="text-xs font-semibold text-white">Stock Ledger</p>
                <p className="mt-0.5 text-[11px] text-slate-400">Row-locked Movement</p>
              </div>
              <div className="rounded-xl border border-white/10 bg-slate-900/70 p-3">
                <div className="mb-1.5 flex items-center justify-between">
                  <Cpu className="size-4 text-amber-400" />
                </div>
                <p className="text-xs font-semibold text-white">AI Forecasting</p>
                <p className="mt-0.5 text-[11px] text-slate-400">7/14/30d & Reorder</p>
              </div>
            </div>
          </div>
        </div>

        <div className="relative flex items-center justify-between border-t border-white/10 pt-4 text-xs text-slate-400">
          <span>Spring Boot 3.3 · MySQL 8 · FastAPI · React 19</span>
          <span className="font-mono text-[11px] text-slate-500">v1.0 Enterprise</span>
        </div>
      </div>

      <div className="relative flex flex-col justify-center bg-background bg-workspace-mesh p-6 sm:p-10 lg:col-span-6 xl:col-span-5">
        <div className="absolute top-4 right-4">
          <Button
            variant="outline"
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

        <div className="mx-auto w-full max-w-md rounded-2xl border border-border/80 bg-card/95 p-6 shadow-[0_12px_40px_-16px_rgba(15,23,42,0.14)] backdrop-blur-sm sm:p-8 dark:border-white/[0.08] dark:shadow-none">
          <div className="mb-6 flex items-center gap-2.5 lg:hidden">
            <div className="flex size-9 items-center justify-center rounded-xl bg-gradient-to-br from-primary to-info text-white">
              <Boxes className="size-4" />
            </div>
            <div>
              <span className="font-heading text-base font-bold">ISCMS</span>
              <p className="text-[11px] text-muted-foreground">Supply Chain ERP</p>
            </div>
          </div>

          <div className="mb-6 space-y-1.5">
            <h2 className="font-heading text-2xl font-bold tracking-tight text-foreground">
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
