import { describe, expect, it } from 'vitest'
import { farmerBalance, farmerLedger, findPurchase, purchases } from './transactions'
import { dashboard } from './dashboard'

/** The design data must agree with itself: register, bill, statement and dashboard. */
describe('design data consistency', () => {
  it('P/2026-27/0111 is the PRD 9.6 worked example', () => {
    const p = findPurchase('u10')!
    expect(p.netWeightKg.toFixed(3)).toBe('4950.000')
    expect(p.grossAmount.toFixed(2)).toBe('123750.00')
    expect(p.netPayable.toFixed(2)).toBe('121864.00')
  })

  it('a farmer balance is purchases - payments - approved deductions (PRD 12.1)', () => {
    // Gurpreet: P/0105 fully paid, P/0111 unpaid -> firm owes exactly P/0111
    expect(farmerBalance('p1').toFixed(2)).toBe(findPurchase('u10')!.netPayable.toFixed(2))
    // Balwant: P/0108 fully paid, then a Rs 15,000 advance -> negative balance
    expect(farmerBalance('p3').toFixed(2)).toBe('-15000.00')
    // Sukhdev: only a cancelled purchase -> settled
    expect(farmerBalance('p4').isZero()).toBe(true)
  })

  it('payment status follows the amount paid', () => {
    for (const p of purchases.filter((x) => x.status === 'confirmed')) {
      const expected = p.paidAmount.isZero() ? 'unpaid' : p.paidAmount.gte(p.netPayable) ? 'paid' : 'partially_paid'
      expect(p.paymentStatus).toBe(expected)
    }
  })

  it('cancelled and draft purchases never reach the ledger', () => {
    expect(farmerLedger('p4')).toHaveLength(0)
    // Paramjit has only a draft purchase: his ledger holds just the opening balance (PRD 16)
    expect(farmerLedger('p8').map((e) => e.kind)).toEqual(['opening'])
  })

  it('dashboard keeps farmer payable and advances apart (guideline 8.1)', () => {
    expect(dashboard.farmerOutstanding.gt(0)).toBe(true)
    // Balwant 15,000 + Kuldeep 5,000. Harjinder's approved Rs 450 deduction only lowers what
    // the firm still owes her on the part-paid P/0110; it is not an advance.
    expect(dashboard.farmerAdvances.toFixed(2)).toBe('20000.00')
  })
})
