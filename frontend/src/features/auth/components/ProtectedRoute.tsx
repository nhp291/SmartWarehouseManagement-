import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { AppBootSkeleton } from '@/components/common/LoadingSkeleton'
import { useAuthStore } from '@/stores/auth.store'

export function ProtectedRoute() {
  const location = useLocation()
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated)
  const isBootstrapping = useAuthStore((s) => s.isBootstrapping)

  if (isBootstrapping) {
    return <AppBootSkeleton />
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }

  return <Outlet />
}
