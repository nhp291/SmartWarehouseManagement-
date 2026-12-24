import type { ReactNode } from 'react'
import { Navigate, Outlet } from 'react-router-dom'
import { useAuthStore } from '@/stores/auth.store'

interface PermissionRouteProps {
  permissions?: readonly string[]
  roles?: readonly string[]
  children?: ReactNode
}

export function PermissionRoute({
  permissions = [],
  roles = [],
  children,
}: PermissionRouteProps) {
  // Subscribe to user so route guards re-evaluate when user permissions change
  useAuthStore((s) => s.user)
  const hasAnyPermission = useAuthStore((s) => s.hasAnyPermission)
  const hasRole = useAuthStore((s) => s.hasRole)

  const permissionOk =
    permissions.length === 0 || hasAnyPermission(permissions)
  const roleOk = roles.length === 0 || roles.some((role) => hasRole(role))

  if (!permissionOk || !roleOk) {
    return <Navigate to="/403" replace />
  }

  return children ? <>{children}</> : <Outlet />
}
