import { describe, expect, it } from 'vitest'
import Decimal from 'decimal.js'
import { allocateOldestFirst, summarizeAllocation, type OpenBill } from './allocation'

const bills: OpenBill[] = [
  { id: 'new', date: '2026-11-28', outstanding: new Decimal('121864') },
  { id: 'old', date: '2026-11-20', outstanding: new Decimal('30000') },
]

describe('payment allocation (PRD 12.3)', () => {
  it('settles the oldest bill first, then the next', () => {
    expect(allocateOldestFirst('50000', bills)).toEqual({ old: '30000.00', new: '20000.00' })
  })

  it('never pays a bill beyond its outstanding; the rest is an advance', () => {
    const allocation = allocateOldestFirst('200000', bills)
    expect(allocation).toEqual({ old: '30000.00', new: '121864.00' })
    const s = summarizeAllocation('200000', bills, allocation)
    expect(s.applied.toFixed(2)).toBe('151864.00')
    expect(s.advance.toFixed(2)).toBe('48136.00')
  })

  it('a payment with no open bill is all advance', () => {
    expect(summarizeAllocation('15000', [], {}).advance.toFixed(2)).toBe('15000.00')
  })

  it('flags a line above the outstanding and a total above the payment', () => {
    const s = summarizeAllocation('20000', bills, { old: '35000' })
    expect(s.lineErrors.old).toBe('over_outstanding')
    expect(s.overApplied).toBe(true)
    expect(s.advance.isZero()).toBe(true)
  })
})

describe('"Pay this bill": the chosen bill is settled first', () => {
  const bills = [
    { id: 'old', date: '2026-11-01', outstanding: new Decimal('1000') },
    { id: 'mid', date: '2026-11-10', outstanding: new Decimal('2000') },
    { id: 'new', date: '2026-11-20', outstanding: new Decimal('3000') },
  ]
  it('the chosen bill first, then the oldest', () => {
    expect(allocateOldestFirst('3500', bills, 'new')).toEqual({ new: '3000.00', old: '500.00', mid: '' })
  })
  it('an unknown or missing bill id falls back to oldest first', () => {
    expect(allocateOldestFirst('3500', bills, 'nope')).toEqual({ old: '1000.00', mid: '2000.00', new: '500.00' })
    expect(allocateOldestFirst('3500', bills)).toEqual({ old: '1000.00', mid: '2000.00', new: '500.00' })
  })
})
