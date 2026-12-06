import type { TFunction } from 'i18next'
import { ApiError } from './client'

/**
 * The sentence to show for a failed call: our translation of the error code (`errors.<CODE>` in
 * the locale files) when there is one, otherwise the backend's own message.
 */
export function errorText(t: TFunction, error: unknown): string {
  if (error instanceof ApiError) return t(`errors.${error.code}`, { defaultValue: error.message })
  return t('errors.INTERNAL_ERROR')
}

export function errorCode(error: unknown): string | undefined {
  return error instanceof ApiError ? error.code : undefined
}
