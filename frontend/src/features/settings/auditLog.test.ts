import { describe, expect, it } from 'vitest'
import { AUDIT_PAGE_SIZE, fetchAuditLog, linkPath } from './auditLog'

const none = { from: '', to: '', user: '', type: '', action: '', activity: '' }

describe('audit log links', () => {
  it('opens a record by id, a register by voucher number, or a settings screen', () => {
    expect(linkPath({ page: 'purchase', id: 'p-1', search: null })).toBe('/purchases/p-1')
    expect(linkPath({ page: 'client', id: 'c-1', search: null })).toBe('/clients/c-1')
    expect(linkPath({ page: 'farmer_deductions', id: 'f-1', search: null })).toBe('/farmers/f-1?tab=deductions')
    expect(linkPath({ page: 'farmer_payments', id: null, search: 'PAY/2026-27/0001' })).toBe('/farmer-payments?q=PAY%2F2026-27%2F0001')
    expect(linkPath({ page: 'mandis', id: null, search: null })).toBe('/settings/mandis')
  })

  it('opens nothing for a record that is gone or a screen it does not know', () => {
    expect(linkPath(null)).toBeNull()
    expect(linkPath({ page: 'purchase', id: null, search: null })).toBeNull()
    expect(linkPath({ page: 'something_new', id: null, search: null })).toBeNull()
  })
})

// Tests run in demo mode: filtered and paged like GET /api/v1/audit-log.
describe('audit log (demo)', () => {
  it('is newest first, paged, and filters by type, action and person', async () => {
    const all = await fetchAuditLog(none, 1)
    expect(all.items.length).toBe(Math.min(all.total, AUDIT_PAGE_SIZE))
    const times = all.items.map((e) => new Date(e.at).getTime())
    expect(times).toEqual([...times].sort((a, b) => b - a))

    const cancels = await fetchAuditLog({ ...none, type: 'purchase', action: 'cancel' }, 1)
    expect(cancels.total).toBeGreaterThan(0)
    expect(cancels.items.every((e) => e.type === 'purchase' && e.action === 'cancel' && e.reason)).toBe(true)

    const person = all.members[0]
    const theirs = await fetchAuditLog({ ...none, user: person.id }, 1)
    expect(theirs.items.every((e) => e.user === person.name)).toBe(true)
  })

  it('filters by India date', async () => {
    expect((await fetchAuditLog({ ...none, from: '2099-01-01' }, 1)).total).toBe(0)
    const day = await fetchAuditLog({ ...none, from: '2026-11-28', to: '2026-11-28' }, 1)
    expect(day.total).toBeGreaterThan(0)
  })
})
