import { useQuery } from '@tanstack/react-query'
import i18next from 'i18next'
import { toast } from 'sonner'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend, onSessionExpired } from '@/services/api/client'
import * as demo from '@/mocks/authStore'

/**
 * The platform admin's session (PRD 4.8), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/admin/auth/login, /logout and /api/v1/admin/me. An admin is a registered
 *   user who is also a platform administrator; other accounts get NOT_PLATFORM_ADMIN. The admin
 *   session opens only the admin API, and the server keeps one session per browser: logging in
 *   here ends a firm session in the same browser (and the other way round).
 * - Demo: the one sample admin account in this browser (mocks/authStore.ts).
 */

export type AdminSession = { name: string; mobile: string }

/** undefined while the first check is running (backend mode only), null when no admin is signed in. */
export const useAdminSession: () => AdminSession | null | undefined = USE_BACKEND ? useBackendAdmin : useDemoAdmin

export const adminAuth = USE_BACKEND
  ? {
      /** Throws ApiError: INVALID_CREDENTIALS, LOGIN_BLOCKED, NOT_PLATFORM_ADMIN, ... */
      async logIn(mobile: string, password: string) {
        const admin = await apiSend<AdminSession>('POST', '/api/v1/admin/auth/login', { mobile, password })
        // The server replaced any firm session of this browser: forget what was cached for it.
        queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== ADMIN_ME[0] })
        queryClient.setQueryData(ADMIN_ME, admin)
      },
      async logOut() {
        try {
          await apiSend<void>('POST', '/api/v1/admin/auth/logout')
        } finally {
          queryClient.setQueryData(ADMIN_ME, null)
          queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== ADMIN_ME[0] })
        }
      },
    }
  : {
      async logIn(mobile: string, password: string) {
        if (!demo.adminLogIn(mobile, password)) {
          throw new ApiError(401, 'INVALID_CREDENTIALS', 'Mobile number or password is wrong.', [], null)
        }
      },
      async logOut() {
        demo.adminLogOut()
      },
    }

// ====================================================================== backend

const ADMIN_ME = ['admin-me'] as const

// The session ended while the admin area is open: back to the admin log in, saying why.
if (USE_BACKEND) {
  onSessionExpired((path) => {
    if (!path.startsWith('/api/v1/admin/') || !queryClient.getQueryData(ADMIN_ME)) return
    queryClient.setQueryData(ADMIN_ME, null)
    toast.error(i18next.t('auth.expired.title'))
  })
}

async function fetchAdmin(): Promise<AdminSession | null> {
  try {
    return await apiGet<AdminSession>('/api/v1/admin/me')
  } catch (error) {
    // 401: nobody signed in; 403: a firm user's session, or no longer an administrator.
    if (error instanceof ApiError && (error.status === 401 || error.status === 403)) return null
    throw error
  }
}

function useBackendAdmin(): AdminSession | null | undefined {
  // Checked again each time the admin area opens: a firm log in in another tab replaces the session.
  const me = useQuery({ queryKey: ADMIN_ME, queryFn: fetchAdmin, staleTime: 0, retry: false })
  if (me.isPending) return undefined
  return me.data ?? null
}

// ====================================================================== demo

function useDemoAdmin(): AdminSession | null {
  return demo.useAdminSession()
}
