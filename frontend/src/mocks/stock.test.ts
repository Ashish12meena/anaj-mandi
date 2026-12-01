import { describe, expect, it } from 'vitest'
import Decimal from 'decimal.js'
import { clientBalance, findSale, sales, stockBalances, stockMovements } from './stock'
import { dashboard } from './dashboard'

describe('stock ledger (PRD 11.3, 11.6)', () => {
  it('never takes a godown + crop below zero', () => {
    for (const m of stockMovements) expect(m.balanceKg.gte(0)).toBe(true)
  })

  it('a purchase enters stock at gross amount / net weight: P/0111 at Rs 25.00/kg', () => {
    const receipt = stockMovements.find((m) => m.ref === 'P/2026-27/0111')!
    expect(receipt.kg.toFixed(3)).toBe('4950.000')
    expect(receipt.costPerKg.toFixed(2)).toBe('25.00')
  })

  it('a sale leaves at the average cost of its moment; margin = receivable - cost - firm-paid', () => {
    for (const s of sales.filter((x) => x.status === 'confirmed')) {
      expect(s.margin.toFixed(2)).toBe(s.netReceivable.minus(s.costOfGoods).minus(s.preview.firmChargesTotal).toFixed(2))
    }
  })

  it('a cancelled sale is reversed: its stock comes back', () => {
    const cancelled = findSale('s38')!
    const lines = stockMovements.filter((m) => m.ref === cancelled.saleNo)
    expect(lines.map((m) => m.type)).toEqual(['sale_dispatch', 'reversal'])
    expect(lines.reduce((s, m) => s.plus(m.kg), new Decimal(0)).isZero()).toBe(true)
  })

  it('the dashboard stock is the sum of the balances', () => {
    const total = stockBalances.reduce((s, b) => s.plus(b.kg), new Decimal(0))
    const dash = dashboard.stockByCrop.reduce((s, c) => s.plus(c.kg), new Decimal(0))
    expect(dash.toFixed(3)).toBe(total.toFixed(3))
  })

  it('a receipt larger than the sale is a client advance (PRD 14.6)', () => {
    expect(clientBalance('k4').toFixed(2)).toBe('-12000.00')
  })
})
