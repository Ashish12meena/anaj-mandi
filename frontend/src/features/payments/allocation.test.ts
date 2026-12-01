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
