import { describe, expect, it } from 'vitest'
import { stockBalances, stockMovements } from '@/mocks/stock'
import { bagDifference } from './bagCount'

describe('bag count correction', () => {
  it('is what was counted less what is held', () => {
    expect(bagDifference('101', 100)).toBe(1)
    expect(bagDifference(' 97 ', 100)).toBe(-3)
    expect(bagDifference('0', 100)).toBe(-100)   // loose grain only
    expect(bagDifference('100', 100)).toBe(0)
  })

  it('needs a whole number of bags', () => {
    for (const typed of ['', ' ', '10.5', '-1', '1e3', 'ten', '10000001']) expect(bagDifference(typed, 100)).toBeNull()
  })

  it('moves bags but no weight or value in the sample stock', () => {
    const rows = stockMovements.filter((m) => m.type === 'bag_correction')
    expect(rows.length).toBeGreaterThan(0)
    for (const m of rows) {
      expect(m.bags).not.toBe(0)
      expect(m.kg.isZero() && m.value.isZero()).toBe(true)
    }
    for (const b of stockBalances) {
      expect(b.bags).toBe(stockMovements.filter((m) => m.godownId === b.godownId && m.cropId === b.cropId).reduce((s, m) => s + m.bags, 0))
    }
  })
})
