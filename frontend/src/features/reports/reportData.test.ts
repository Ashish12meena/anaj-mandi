import { describe, expect, it } from 'vitest'
import { dashboardFromWire, financialYearOf, positionFromWire, profitFromWire, recentLink, type DashboardWire, type ProfitWire } from './reportData'

const totals = { count: 0, weightKg: '0.000', amount: '0.00' }

describe('reports (wire)', () => {
  it('reads the profit report, netting stock gains and losses', () => {
    const w: ProfitWire = {
      grossSales: '7500.00', saleDeductions: '0.00', netSales: '7500.00', costOfGoods: '6000.00', farmerDeductions: '100.00',
      approvedDeductions: '300.00', expenses: '250.00', stockGain: '10.00', stockLoss: '40.00', otherIncome: '0.00', profit: '1620.00',
      saleCount: 1,
      expensesByCategory: [
        { id: 'c1', nameEn: 'Labour', nameHi: null, systemKey: 'LABOUR', amount: '200.00' },
        { id: null, nameEn: null, nameHi: null, systemKey: null, amount: '50.00' },
      ],
    }
    const p = profitFromWire(w)
    expect(p.stockAdjustments.toFixed(2)).toBe('-30.00')
    expect(p.profit.toFixed(2)).toBe('1620.00')
    expect(p.expensesByCategory[0]).toMatchObject({ key: 'c1', category: { systemKey: 'labour', name_en: 'Labour' } })
    expect(p.expensesByCategory[1]).toMatchObject({ key: 'other-1', category: { systemKey: null, name_en: '' } })
  })

  it('reads every figure of the financial overview', () => {
    const p = positionFromWire({
      asOf: '2026-12-10', goLiveDate: '2026-04-01', cash: [{ id: 'a1', name: 'Cash', balance: '49300.00' }],
      cashTotal: '49300.00', stockValue: '4000.00', notReceivedValue: '0.00', clientReceivables: '7500.00', farmerAdvances: '1000.00',
      assets: '61800.00', farmerPayables: '9600.00', clientAdvances: '0.00', unpaidExpenses: '50.00', liabilities: '9650.00',
      openingNet: '50000.00', ownerAdded: '1000.00', ownerWithdrawn: '500.00', profitToDate: '1650.00', ownerSide: '52150.00',
    })
    expect(p.cash[0].balance.toFixed(2)).toBe('49300.00')
    expect(p.assets.minus(p.liabilities).toFixed(2)).toBe(p.ownerSide.toFixed(2))
    expect(p.ownerWithdrawn.toFixed(2)).toBe('500.00')
  })

  it('reads the dashboard and links each recent record to where it opens', () => {
    const w: DashboardWire = {
      today: '2026-12-10', purchasesToday: { count: 1, weightKg: '500.000', amount: '10000.00' }, salesToday: totals,
      farmerPayables: '9600.00', farmerAdvances: '0.00', clientReceivables: '0.00', clientAdvances: '0.00',
      stock: [{ cropId: 'c1', nameEn: 'Wheat', nameHi: 'गेहूं', quantityKg: '200.000', value: '4000.00' }],
      notReceivedValue: '0.00', accounts: [], totalMoney: '0.00', unpaidExpenseCount: 1, unpaidExpenses: '50.00',
      pendingDeductionCount: 0, pendingDeductions: '0.00',
      recent: [
        { kind: 'PURCHASE', id: 'p1', date: '2026-12-10', number: 'P/1', partyId: 'f1', party: 'Jagtar', amount: '9900.00' },
        { kind: 'FARMER_PAYMENT', id: 'fp1', date: '2026-12-10', number: null, partyId: 'f1', party: 'Jagtar', amount: '100.00' },
      ],
    }
    const d = dashboardFromWire(w)
    expect(d.purchasesToday!.weightKg.toFixed(3)).toBe('500.000')
    expect(d.stock[0]).toMatchObject({ key: 'c1', crop: { name_en: 'Wheat', name_hi: 'गेहूं' } })
    expect(d.unpaidExpenses).toMatchObject({ count: 1 })
    expect(d.recent.map((r) => [r.kind, r.to])).toEqual([['purchase', '/purchases/p1'], ['farmer_payment', '/farmers/f1?tab=payments']])
    expect(d.recent[1].number).toBe('')
  })

  it('keeps the dashboard figures the person may not see empty, not zero', () => {
    const d = dashboardFromWire({
      today: '2026-12-10', purchasesToday: null, salesToday: null, farmerPayables: null, farmerAdvances: null, clientReceivables: null,
      clientAdvances: null, stock: [], notReceivedValue: null, accounts: [], totalMoney: null, unpaidExpenseCount: 0, unpaidExpenses: null,
      pendingDeductionCount: 0, pendingDeductions: null, recent: [],
    })
    expect(d).toMatchObject({ purchasesToday: null, salesToday: null, totalMoney: null })
  })

  it('links each kind of record', () => {
    expect(recentLink('sale', 's1', 'c1', 'S/1')).toBe('/sales/s1')
    expect(recentLink('client_receipt', 'r1', 'c1', 'R/1')).toBe('/clients/c1?tab=receipts')
    expect(recentLink('client_receipt', 'r1', null, 'R/1')).toBeUndefined()
    expect(recentLink('expense', 'e1', null, 'E/2026-27/1')).toBe('/expenses?q=E%2F2026-27%2F1')
  })

  it('names the financial year from April', () => {
    expect(financialYearOf('2026-12-10')).toBe('2026-27')
    expect(financialYearOf('2027-03-31')).toBe('2026-27')
    expect(financialYearOf('2027-04-01')).toBe('2027-28')
  })
})
