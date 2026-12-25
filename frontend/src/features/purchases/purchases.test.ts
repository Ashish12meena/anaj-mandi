import { describe, expect, it } from 'vitest'
import { findSameParchi, loadPurchases, type ParchiCheck, type PurchaseFilters } from './purchases'

// Tests run in demo mode: the same rules as GET /api/v1/purchases and /purchases/same-parchi.
const none: PurchaseFilters = { from: '', to: '', mandi: '', crop: '', q: '', status: '', payment: '', stock: '' }
const check = (c: Partial<ParchiCheck>) => findSameParchi({ number: '17', mandiId: 'm1', date: '2026-11-29', exceptId: null, ...c })
  .then((found) => found.map((p) => p.billNo))

describe('Boli Parchi No. (demo)', () => {
  it('warns for the same number in the same mandi and financial year', async () => {
    expect(await check({})).toEqual(['P/2026-27/0111'])
    expect(await check({ number: ' 17 ' })).toEqual(['P/2026-27/0111'])
    expect(await check({ date: '2027-03-31' })).toEqual(['P/2026-27/0111'])
    expect(await check({ mandiId: 'm2' })).toEqual(['P/2026-27/0109'])   // its own number 17
  })

  it('does not warn for itself, another year, a part of a number, or none', async () => {
    expect(await check({ exceptId: 'u10' })).toEqual([])
    expect(await check({ date: '2027-04-01' })).toEqual([])
    expect(await check({ date: '2026-03-31' })).toEqual([])
    expect(await check({ number: '1' })).toEqual([])
    expect(await check({ number: ' ' })).toEqual([])
  })

  it('is found by the register search', async () => {
    const found = await loadPurchases({ ...none, q: '18' }, 1)
    expect(found.items.map((p) => p.details.lotRef)).toContain('18')
  })
})
