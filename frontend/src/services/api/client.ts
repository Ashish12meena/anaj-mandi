import { randomUuid } from '@/utils/uuid'

/**
 * Minimal API client. All calls go to the same address as the app
 * (/api/v1/...), with the session cookie (Tech Stack 2.3, 7.3).
 *
 * Every backend response (except 204) is the standard envelope
 * (backend/docs/architecture.md section 6.8):
 *   { success, status, code, message, data, errors[], meta{requestId, timestamp, path} }
 * apiGet/apiSend return `data` on success and throw ApiError otherwise.
 *
 * Typed request/response shapes will come from `npm run gen:api`
 * (src/api/schema.d.ts, generated from the backend OpenAPI description).
 */

export type FieldViolation = { field: string; code: string; message: string }

type Envelope<T> = {
  success: boolean
  status: number
  code: string
  message: string
  data: T
  errors: FieldViolation[]
  meta: { requestId: string; timestamp: string; path: string }
}

export class ApiError extends Error {
  readonly status: number
  /** Wire code, e.g. VALIDATION_FAILED, PURCHASE_LOCKED_PERIOD. Translate it with t(`errors.${code}`). */
  readonly code: string
  /** Field errors of a 422, one per invalid field. */
  readonly errors: FieldViolation[]
  /** Quote this when reporting a problem; it is on every backend log line. */
  readonly requestId: string | null

  constructor(status: number, code: string, message: string, errors: FieldViolation[], requestId: string | null) {
    super(message)
    this.status = status
    this.code = code
    this.errors = errors
    this.requestId = requestId
  }
}

/** A new idempotency key for one user action (a UUID: 36 characters the backend accepts). */
export function newActionKey(): string {
  return randomUuid()
}

export async function apiGet<T>(path: string): Promise<T> {
  return request<T>(path, { method: 'GET' })
}

/**
 * Create, confirm, cancel and payment calls need `idempotencyKey`
 * (backend/docs/architecture.md section 6.5). Make ONE key when the user starts the
 * action (e.g. when the confirm dialog opens) and send the same key on every retry,
 * so a double tap or a network retry is answered once and never saved twice.
 */
export async function apiSend<T>(
  method: 'POST' | 'PUT' | 'PATCH' | 'DELETE',
  path: string,
  body?: unknown,
  options: { idempotencyKey?: string } = {},
): Promise<T> {
  const send = async (freshToken: boolean) => {
    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    if (options.idempotencyKey) headers['X-Idempotency-Key'] = options.idempotencyKey
    const token = await csrfToken(freshToken)
    if (token) headers[CSRF_HEADER] = token
    return request<T>(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  }
  try {
    return await send(false)
  } catch (error) {
    // The token cookie was stale (e.g. the server restarted): fetch a new one and try once more.
    if (error instanceof ApiError && error.code === 'CSRF_TOKEN_INVALID') return send(true)
    throw error
  }
}

/** A new key for one user action. */
export function newIdempotencyKey(): string {
  return randomUuid()
}

/*
 * CSRF (backend SecurityConfig): the server sets a readable XSRF-TOKEN cookie, and every
 * POST/PUT/PATCH/DELETE sends it back in the X-XSRF-TOKEN header. Any GET to the API sets the
 * cookie, so when it is missing we make one small GET first.
 */
const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

function readCookie(name: string): string | undefined {
  const entry = document.cookie.split('; ').find((c) => c.startsWith(`${name}=`))
  return entry ? decodeURIComponent(entry.slice(name.length + 1)) : undefined
}

async function csrfToken(fresh: boolean): Promise<string | undefined> {
  if (fresh) document.cookie = `${CSRF_COOKIE}=; Max-Age=0; path=/`
  const current = readCookie(CSRF_COOKIE)
  if (current) return current
  try {
    await fetch('/api/v1/system/info', { credentials: 'include' })
  } catch {
    return undefined // the send that follows reports the network problem
  }
  return readCookie(CSRF_COOKIE)
}

/** Refusals that mean the person's role or ticks changed since this device last asked. */
const ACCESS_CODES = ['PERMISSION_REQUIRED', 'OWNER_ONLY']
let accessRefused: () => void = () => {}

/** Sets what happens when the server refuses an action for lack of permission (features/auth/session.ts). */
export function onAccessRefused(listener: () => void) {
  accessRefused = listener
}

async function request<T>(path: string, init: RequestInit): Promise<T> {
  let response: Response
  try {
    response = await fetch(path, { credentials: 'include', ...init })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'Cannot reach the server. Check the internet connection.', [], null)
  }
  if (response.status === 204) return undefined as T

  const requestId = response.headers.get('X-Request-Id')
  let envelope: Envelope<T> | null = null
  try {
    envelope = (await response.json()) as Envelope<T>
  } catch {
    // Not JSON (e.g. a proxy error page when the backend is down)
  }

  if (!response.ok || !envelope?.success) {
    if (envelope && ACCESS_CODES.includes(envelope.code)) accessRefused()
    throw new ApiError(
      response.status,
      // No envelope with a 5xx: the backend itself did not answer (e.g. not started; the dev
      // proxy then replies 500 with an empty body).
      envelope?.code ?? (response.status >= 500 ? 'SERVER_UNREACHABLE' : 'BAD_REQUEST'),
      envelope?.message ?? response.statusText,
      envelope?.errors ?? [],
      envelope?.meta?.requestId ?? requestId,
    )
  }
  return envelope.data
}
