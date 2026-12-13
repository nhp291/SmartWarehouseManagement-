import { create } from 'zustand'
import type { AuthTokenResponse, CurrentUser } from '@/types/auth'

/**
 * Security policy for JWT storage in ISCMS Frontend:
 * - Short-lived accessToken (15m) is held strictly in memory (never in localStorage).
 * - Rotating refreshToken is held in tab-scoped sessionStorage so F5 reload can silently
 *   restore the session via POST /api/v1/auth/refresh without persisting long-lived tokens
 *   in localStorage across browser sessions.
 */
const REFRESH_TOKEN_SESSION_KEY = 'iscms.session.rt'

function readSessionRefreshToken(): string | null {
  try {
    return window.sessionStorage.getItem(REFRESH_TOKEN_SESSION_KEY)
  } catch {
    return null
  }
}

function writeSessionRefreshToken(token: string | null) {
  try {
    if (token) {
      window.sessionStorage.setItem(REFRESH_TOKEN_SESSION_KEY, token)
    } else {
      window.sessionStorage.removeItem(REFRESH_TOKEN_SESSION_KEY)
    }
  } catch {
    // Ignore storage restriction errors in strict privacy contexts
  }
}

interface AuthState {
  accessToken: string | null
  refreshToken: string | null
  user: CurrentUser | null
  isAuthenticated: boolean
  isBootstrapping: boolean
  setSession: (payload: AuthTokenResponse) => void
  setUser: (user: CurrentUser) => void
  setBootstrapping: (bootstrapping: boolean) => void
  clearSession: () => void
  hasPermission: (permission: string) => boolean
  hasAnyPermission: (permissions: readonly string[]) => boolean
  hasRole: (role: string) => boolean
}

export const useAuthStore = create<AuthState>()((set, get) => ({
  accessToken: null,
  refreshToken: readSessionRefreshToken(),
  user: null,
  isAuthenticated: false,
  isBootstrapping: true,

  setSession: (payload) => {
    writeSessionRefreshToken(payload.refreshToken)
    set({
      accessToken: payload.accessToken,
      refreshToken: payload.refreshToken,
      user: payload.user,
      isAuthenticated: true,
      isBootstrapping: false,
    })
  },

  setUser: (user) => set({ user }),

  setBootstrapping: (isBootstrapping) => set({ isBootstrapping }),

  clearSession: () => {
    writeSessionRefreshToken(null)
    set({
      accessToken: null,
      refreshToken: null,
      user: null,
      isAuthenticated: false,
      isBootstrapping: false,
    })
  },

  hasPermission: (permission) => {
    const perms = get().user?.permissions
    return Array.isArray(perms) && perms.includes(permission)
  },

  hasAnyPermission: (permissions) => {
    if (permissions.length === 0) return true
    const perms = get().user?.permissions
    if (!Array.isArray(perms)) return false
    return permissions.some((p) => perms.includes(p))
  },

  hasRole: (role) => {
    const roles = get().user?.roles
    return Array.isArray(roles) && roles.includes(role)
  },
}))
