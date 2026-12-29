import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { apiGet, apiSend, onSessionExpired, REQUEST_TIMEOUT_MS } from './client'

const reply = (status: number, code: string, data: unknown = null) =>
  new Response(JSON.stringify({ success: status < 400, status, code, message: code, data, errors: [] }), { status })
/** A server that never answers; it gives up only when the caller does. */
const silent = (_path: string, init: RequestInit) =>
  new Promise<Response>((_, reject) => init.signal!.addEventListener('abort', () => reject(new Error('aborted'))))

beforeEach(() => { vi.useFakeTimers(); vi.stubGlobal('document', { cookie: 'XSRF-TOKEN=abc' }) })
afterEach(() => { vi.useRealTimers(); vi.unstubAllGlobals() })

describe('a server that does not answer', () => {
  const codeOf = async (call: Promise<unknown>) => {
    const caught = call.catch((e: { code: string }) => e.code)
    await vi.advanceTimersByTimeAsync(REQUEST_TIMEOUT_MS)
    return caught
  }
  beforeEach(() => vi.stubGlobal('fetch', vi.fn(silent)))

  it('says to try again when that cannot save anything twice', async () => {
    expect(await codeOf(apiGet('/api/v1/crops'))).toBe('REQUEST_TIMEOUT')
    expect(await codeOf(apiSend('PUT', '/api/v1/crops/1', {}))).toBe('REQUEST_TIMEOUT')
    expect(await codeOf(apiSend('POST', '/api/v1/sales', {}, { idempotencyKey: 'k' }))).toBe('REQUEST_TIMEOUT')
  })
  it('says to check first when a save has no idempotency key', async () => {
    expect(await codeOf(apiSend('POST', '/api/v1/crops', {}))).toBe('SAVE_UNCONFIRMED')
  })
  it('also gives up when the answer stops half way', async () => {
    vi.stubGlobal('fetch', vi.fn(async (_p: string, init: RequestInit) => ({
      ok: true, status: 200, headers: new Headers(), json: () => silent('', init),
    })))
    expect(await codeOf(apiGet('/api/v1/crops'))).toBe('REQUEST_TIMEOUT')
  })
})

describe('an ended session', () => {
  it('is reported for UNAUTHORIZED only, not for a wrong password', async () => {
    const heard = vi.fn()
    onSessionExpired(heard)
    vi.stubGlobal('fetch', vi.fn(async () => reply(401, 'INVALID_CREDENTIALS')))
    await expect(apiSend('POST', '/api/v1/auth/login', {})).rejects.toMatchObject({ code: 'INVALID_CREDENTIALS' })
    expect(heard).not.toHaveBeenCalled()
    vi.stubGlobal('fetch', vi.fn(async () => reply(401, 'UNAUTHORIZED')))
    await expect(apiGet('/api/v1/crops')).rejects.toMatchObject({ code: 'UNAUTHORIZED' })
    expect(heard).toHaveBeenCalledExactlyOnceWith('/api/v1/crops')
  })
})
