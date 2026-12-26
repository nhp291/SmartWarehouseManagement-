import { useEffect, type ReactNode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { BrowserRouter } from 'react-router-dom'
import { Toaster } from 'sonner'
import { performTokenRefresh } from '@/lib/axios'
import { useAuthStore } from '@/stores/auth.store'
import { applyThemeToDocument, useUiStore } from '@/stores/ui.store'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 60_000,
      gcTime: 5 * 60_000,
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
})

function SessionBootstrap({ children }: { children: ReactNode }) {
  const setBootstrapping = useAuthStore((s) => s.setBootstrapping)
  const theme = useUiStore((s) => s.theme)

  useEffect(() => {
    applyThemeToDocument(theme)
  }, [theme])

  useEffect(() => {
    let active = true
    const initSession = async () => {
      const { refreshToken, accessToken } = useAuthStore.getState()
      if (accessToken) {
        if (active) setBootstrapping(false)
        return
      }
      if (!refreshToken) {
        if (active) setBootstrapping(false)
        return
      }
      await performTokenRefresh()
      if (active) {
        setBootstrapping(false)
      }
    }
    void initSession()
    return () => {
      active = false
    }
  }, [setBootstrapping])

  return <>{children}</>
}

export function AppProviders({ children }: { children: ReactNode }) {
  const theme = useUiStore((s) => s.theme)

  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <SessionBootstrap>
          {children}
          <Toaster
            richColors
            position="top-right"
            theme={theme === 'dark' ? 'dark' : 'light'}
          />
        </SessionBootstrap>
      </BrowserRouter>
    </QueryClientProvider>
  )
}
