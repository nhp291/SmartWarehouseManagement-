import { Outlet } from 'react-router-dom'
import { FloatingAiChat } from '@/features/ai/components/FloatingAiChat'
import { Header } from './Header'
import { Sidebar } from './Sidebar'

export function AppShell() {
  return (
    <div className="flex min-h-screen bg-background bg-workspace-mesh text-foreground">
      <Sidebar />
      <div className="flex min-w-0 flex-1 flex-col">
        <Header />
        <main className="flex-1 p-4 sm:p-6 lg:p-8">
          <div className="mx-auto w-full max-w-[1440px] space-y-6">
            <Outlet />
          </div>
        </main>
      </div>
      <FloatingAiChat />
    </div>
  )
}
