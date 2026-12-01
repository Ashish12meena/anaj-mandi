import { describe, expect, it } from 'vitest'
import Decimal from 'decimal.js'
import { accountBook, accountsWithBalance, expenses, expensesForSource, totalMoney, unpaidExpenses } from './money'
import { farmerPayments } from './transactions'
import { clientReceipts, sales } from './stock'
import { moneyAccounts } from './data'
import { dashboard } from './dashboard'

const sum = (ds: Decimal[]) => ds.reduce((s, d) => s.plus(d), new Decimal(0))

describe('cash and bank books (PRD 13)', () => {
  it('no active account goes below zero in the sample data', () => {
    for (const a of moneyAccounts) {
      const low = accountBook(a.id).filter((e) => e.balance.isNegative())
      expect(low, a.name).toEqual([])
    }
  })

  it('total money = opening + receipts - payments - paid expenses + owner net (transfers net to zero)', () => {
    const opening = sum(moneyAccounts.map((a) => new Decimal(a.openingBalance)))
    const paidExpenses = sum(expenses.filter((e) => e.payment).map((e) => e.amount))
    const expected = opening.plus(sum(clientReceipts.map((r) => r.amount))).minus(sum(farmerPayments.map((p) => p.amount)))
      .minus(paidExpenses).plus(200000).minus(25000)
    expect(totalMoney.toFixed(2)).toBe(expected.toFixed(2))
    expect(sum(accountsWithBalance.map((a) => a.balance)).toFixed(2)).toBe(totalMoney.toFixed(2))
  })

  it('firm-paid freight on a confirmed sale is one automatic expense; a cancelled sale has none', () => {
    const s41 = sales.find((s) => s.id === 's41')!
    const auto = expensesForSource('sale', 's41')
    expect(auto).toHaveLength(1)
    expect(auto[0].amount.toFixed(2)).toBe(s41.preview.firmChargesTotal.toFixed(2))
    expect(expensesForSource('sale', 's38')).toHaveLength(0)
  })

  it('dashboard unpaid expenses come from the expense register', () => {
    expect(dashboard.unpaidExpenses.count).toBe(unpaidExpenses.length)
    expect(dashboard.unpaidExpenses.amount.toFixed(2)).toBe(sum(unpaidExpenses.map((e) => e.amount)).toFixed(2))
  })
})
