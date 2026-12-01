import { describe, expect, it } from 'vitest'
import { GO_LIVE, openingNet, positionAsOf, profitFor } from './finance'
import { TODAY } from './data'
import { sales } from './stock'

describe('profit and financial overview (PRD 17.3, 19.6)', () => {
  it('assets - liabilities = opening net position + owner money + profit, on every date', () => {
    for (const asOf of [GO_LIVE, '2026-11-15', '2026-11-23', '2026-11-27', TODAY]) {
      const p = positionAsOf(asOf)
      expect(p.assets.minus(p.liabilities).toFixed(2), asOf).toBe(p.ownerSide.toFixed(2))
    }
  })

  it('on the go-live date the position is the opening balances only', () => {
    const p = positionAsOf(GO_LIVE)
    expect(p.profitToDate.isZero()).toBe(true)
    expect(p.assets.minus(p.liabilities).toFixed(2)).toBe(openingNet.total.toFixed(2))
  })

  it('a cancelled sale is not in profit', () => {
    const p = profitFor(GO_LIVE, TODAY)
    expect(p.saleCount).toBe(sales.filter((s) => s.status === 'confirmed').length)
  })
})
