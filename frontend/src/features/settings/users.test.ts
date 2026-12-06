import { describe, expect, it } from 'vitest'
import { ApiError } from '@/services/api/client'
import { usersApi } from './users'

// Tests run in demo mode: the same rules and error codes as /api/v1/firm-users.
const code = (p: Promise<unknown>) => p.then(() => 'OK', (e: unknown) => (e instanceof ApiError ? e.code : String(e)))

describe('firm users (demo)', () => {
  it('adds a number with no account as waiting for the first sign-in, once', async () => {
    const added = await usersApi.add('t1', { name: '  Mohan   Lal ', mobile: '+91 91234 56780', role: 'staff' })
    expect(added).toMatchObject({ name: 'Mohan Lal', mobile: '9123456780', role: 'staff', status: 'invited', you: false })
    expect(await code(usersApi.add('t1', { name: 'Again', mobile: '9123456780', role: 'staff' }))).toBe('MEMBER_ALREADY_ADDED')
    expect(await code(usersApi.add('t1', { name: 'X', mobile: '12345', role: 'staff' }))).toBe('VALIDATION_FAILED')
  })

  it('never changes your own access', async () => {
    expect(await code(usersApi.deactivate('t2', 'us1'))).toBe('MEMBER_IS_YOU')
    expect(await code(usersApi.setRole('t2', 'us1', 'staff'))).toBe('MEMBER_IS_YOU')
  })

  it('brings a deactivated member back, and refuses unknown ones', async () => {
    expect((await usersApi.reactivate('t3', 'us5')).status).toBe('active')
    expect((await usersApi.deactivate('t3', 'us3')).status).toBe('deactivated')
    expect(await code(usersApi.deactivate('t3', 'nobody'))).toBe('MEMBER_NOT_FOUND')
  })
})
