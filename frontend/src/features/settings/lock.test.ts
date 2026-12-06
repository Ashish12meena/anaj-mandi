import { describe, expect, it } from 'vitest'
import { ApiError } from '@/services/api/client'
import { firms } from '@/mocks/data'
import { lockApi } from './lock'

// Tests run in demo mode: the same rules and error codes as /api/v1/lock.
const code = (p: Promise<unknown>) => p.then(() => 'OK', (e: unknown) => (e instanceof ApiError ? e.code : String(e)))
const f1 = firms[0].id

describe('lock date (demo)', () => {
  it('locks later, refuses a future date, and needs a reason to unlock', async () => {
    // The first sample firm went live on 1 Nov 2026 and is locked up to 31 Oct 2026; today is 29 Nov 2026.
    expect(await code(lockApi.setLockDate(f1, '2026-11-30', ''))).toBe('LOCK_DATE_IN_FUTURE')
    const locked = await lockApi.setLockDate(f1, '2026-11-15', '')
    expect(locked.lockDate).toBe('2026-11-15')
    expect(locked.history[0]).toMatchObject({ type: 'lock', from: '2026-10-31', to: '2026-11-15' })
    expect(firms[0].lockDate).toBe('2026-11-15')

    expect(await code(lockApi.setLockDate(f1, '2026-11-10', '  '))).toBe('VALIDATION_FAILED')
    const unlocked = await lockApi.setLockDate(f1, null, ' CA  asked ')
    expect(unlocked.lockDate).toBeNull()
    expect(unlocked.history[0]).toMatchObject({ type: 'unlock', from: '2026-11-15', to: null, reason: 'CA asked' })
    expect(unlocked.history.map((h) => h.type)).toEqual(['unlock', 'lock', 'lock'])
  })

  it('closes only an ended year of the firm', async () => {
    expect(await code(lockApi.closeYear(f1, '2026-27'))).toBe('YEAR_NOT_ENDED')
    expect(await code(lockApi.closeYear(f1, '2024-25'))).toBe('VALIDATION_FAILED')
  })
})
