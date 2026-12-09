import { describe, expect, it } from 'vitest'
import Decimal from 'decimal.js'
import { previewSale, type SaleSettings } from './saleCalculation'

/** PRD 17.5: weighment Rs 200 deducted by the mill, freight Rs 2,000 paid by the firm. */
const settings: SaleSettings = {
  charges: [
    { id: 'w', nameEn: 'Weighment (mill)', basis: 'fixed', rate: '200', treatment: 'deduct_from_invoice', autoApply: true },
    { id: 'f', nameEn: 'Freight', basis: 'per_quintal', rate: '50', treatment: 'firm_pays', autoApply: true },
    { id: 'u', nameEn: 'Unloading at mill', basis: 'per_quintal', rate: '5', treatment: 'other_party', autoApply: true },
  ],
}
// PRD 17.5 stock: 4,950 kg at an average of Rs 25.00/kg (Rs 1,23,750 / 4,950 kg)
const stock = { availableKg: new Decimal('4950'), avgCostPerKg: new Decimal('25'), valueRs: new Decimal('123750') }

describe('sale preview - PRD 17.5 worked example', () => {
  const p = previewSale({ quantityKg: '4000', rate: '2700', rateUnit: 'per_quintal', stock }, settings)

  it('shows all four figures of PRD 14.4', () => {
    expect(p.grossAmount?.value.toFixed(2)).toBe('108000.00')
    expect(p.invoiceDeductionsTotal.toFixed(2)).toBe('200.00')
    expect(p.netReceivable?.toFixed(2)).toBe('107800.00')
    expect(p.costOfGoods?.toFixed(2)).toBe('100000.00')
    expect(p.firmChargesTotal.toFixed(2)).toBe('2000.00')
    expect(p.margin?.toFixed(2)).toBe('5800.00')
  })

  it('leaves 950 kg in stock, valued at Rs 23,750', () => {
    expect(p.stockAfterKg?.toFixed(0)).toBe('950')
    expect(p.stockAfterKg!.times(stock.avgCostPerKg).toFixed(2)).toBe('23750.00')
  })

  it('"paid by another party" has no money effect', () => {
    expect(p.otherLines[0].final.toFixed(2)).toBe('200.00')     // 40 qtl x Rs 5
    expect(p.netReceivable?.toFixed(2)).toBe('107800.00')
  })
})

describe('stock check (PRD 14.5, 11.6)', () => {
  it('flags a sale larger than the available stock', () => {
    const p = previewSale({ quantityKg: '5000', rate: '2700', rateUnit: 'per_quintal', stock }, settings)
    expect(p.insufficientStock).toBe(true)
    expect(p.stockAfterKg?.toFixed(0)).toBe('-50')
  })
})
