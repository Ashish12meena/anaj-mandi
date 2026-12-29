// @vitest-environment jsdom
import { beforeEach, expect, it, vi } from 'vitest'

const me = (activeFirmId: string, firmIds = ['a', 'b']) => ({
  name: 'Test', mobile: '9876543210', email: null, alternateMobile: null, city: null, state: null, address: null,
  preferredLanguage: null, firms: firmIds.map((id) => ({ id, name: id, city: null, role: 'OWNER' })), activeFirmId, permissions: [],
})
const calls: string[] = []
/** Answers by "METHOD path"; the log in opens firm b, as if another device had switched to it. */
function server(answers: Record<string, unknown>) {
  vi.stubGlobal('fetch', vi.fn(async (path: string, init: RequestInit) => {
    const call = `${init.method} ${path}`
    calls.push(call)
    const known = call in answers
    return new Response(JSON.stringify({
      success: known, status: known ? 200 : 401, code: known ? 'OK' : 'UNAUTHORIZED', message: '', data: answers[call], errors: [],
    }), { status: known ? 200 : 401 })
  }))
}

beforeEach(() => {
  vi.resetModules()
  vi.stubEnv('VITE_USE_BACKEND', 'true')
  document.cookie = 'XSRF-TOKEN=abc'
  calls.length = 0
})

it('logs in again and goes back to the firm the open page belongs to', async () => {
  const { auth, resumeSession } = await import('./session')
  const { queryClient } = await import('@/app/providers/queryClient')
  server({ 'POST /api/v1/auth/login': me('a') })
  await auth.logIn('9876543210', 'x')
  calls.length = 0

  server({ 'POST /api/v1/auth/login': me('b'), 'PUT /api/v1/me/active-firm': null, 'GET /api/v1/me': me('a') })
  await resumeSession('x')
  expect(calls).toEqual(['POST /api/v1/auth/login', 'PUT /api/v1/me/active-firm', 'GET /api/v1/me'])
  expect(queryClient.getQueryData(['me'])).toMatchObject({ activeFirmId: 'a' })
})

it('does not show another firm under the page when going back fails', async () => {
  const { auth, resumeSession } = await import('./session')
  const { queryClient } = await import('@/app/providers/queryClient')
  server({ 'POST /api/v1/auth/login': me('a') })
  await auth.logIn('9876543210', 'x')
  server({ 'POST /api/v1/auth/login': me('b') })
  await expect(resumeSession('x')).rejects.toMatchObject({ code: 'UNAUTHORIZED' })
  expect(queryClient.getQueryData(['me'])).toMatchObject({ activeFirmId: 'a' })
})
