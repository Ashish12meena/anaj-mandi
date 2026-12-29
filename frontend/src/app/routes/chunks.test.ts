// @vitest-environment jsdom
import { beforeEach, expect, it, vi } from 'vitest'
import { loadScreen, mayReloadForNewVersion, ScreenLoadError } from './chunks'

beforeEach(() => { sessionStorage.clear(); vi.restoreAllMocks() })
const missing = () => loadScreen(() => Promise.reject(new TypeError('gone'))).catch((e: unknown) => e)

it('reloads once for a missing screen file, not again and again', async () => {
  const error = await missing()
  expect(error).toBeInstanceOf(ScreenLoadError)
  expect(mayReloadForNewVersion(error, 1_000_000)).toBe(true)
  expect(mayReloadForNewVersion(error, 1_010_000)).toBe(false)
  expect(mayReloadForNewVersion(error, 1_070_000)).toBe(true)
})

it('does not reload for an ordinary crash or without a connection', async () => {
  expect(mayReloadForNewVersion(new Error('bug'), 1_000_000)).toBe(false)
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)
  expect(mayReloadForNewVersion(await missing(), 1_000_000)).toBe(false)
})
