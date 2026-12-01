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
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (options.idempotencyKey) headers['X-Idempotency-Key'] = options.idempotencyKey
  return request<T>(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

/** A new key for one user action. */
export function newIdempotencyKey(): string {
  return crypto.randomUUID()
}

async function request<T>(path: string, init: RequestInit): Promise<T> {
  const response = await fetch(path, { credentials: 'include', ...init })
  if (response.status === 204) return undefined as T

  const requestId = response.headers.get('X-Request-Id')
  let envelope: Envelope<T> | null = null
  try {
    envelope = (await response.json()) as Envelope<T>
  } catch {
    // Not JSON (e.g. a proxy error page when the backend is down)
  }

  if (!response.ok || !envelope?.success) {
    throw new ApiError(
      response.status,
      envelope?.code ?? (response.status >= 500 ? 'INTERNAL_ERROR' : 'BAD_REQUEST'),
      envelope?.message ?? response.statusText,
      envelope?.errors ?? [],
      envelope?.meta?.requestId ?? requestId,
    )
  }
  return envelope.data
}
