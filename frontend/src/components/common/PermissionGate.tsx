import type { ReactNode } from 'react'
import { useAuthStore } from '@/stores/auth.store'

interface PermissionGateProps {
  permission?: string
  anyPermissions?: readonly string[]
  fallback?: ReactNode
  children: ReactNode
}

export function PermissionGate({
  permission,
  anyPermissions,
  fallback = null,
  children,
}: PermissionGateProps) {
  // Subscribe to user so permission gates re-render when user permissions change
  useAuthStore((s) => s.user)
  const hasPermission = useAuthStore((s) => s.hasPermission)
  const hasAnyPermission = useAuthStore((s) => s.hasAnyPermission)

  const allowed = permission
    ? hasPermission(permission)
    : anyPermissions
      ? hasAnyPermission(anyPermissions)
      : true

  return allowed ? <>{children}</> : <>{fallback}</>
}
