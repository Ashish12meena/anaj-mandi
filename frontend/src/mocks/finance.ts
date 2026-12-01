/**
 * STATIC DESIGN DATA - profit (PRD 17.3) and the Financial Overview (PRD 19.6), worked out from
 * the same sample records as every register, so all screens agree. Everything is "based on
 * recorded data": nothing here is typed in.
 */
import Decimal from 'decimal.js'
import { clients, farmers, firms, moneyAccounts, openingPartyBalances, openingStock } from './data'
import { deductionRequests, farmerLedger, purchases } from './transactions'
import { clientLedger, sales, stockMovements } from './stock'
import { accountBook, expenses, ownerEntries, type ExpenseCategory } from './money'

const ZERO = new Decimal(0)
const sum = (ds: Decimal[]) => ds.reduce((s, d) => s.plus(d), ZERO)
const inRange = (date: string, from: string, to: string) => date >= from && date <= to
export const GO_LIVE = firms[0].goLiveDate

// ------------------------------------------------------------------ profit (PRD 17.3)
export type Profit = {
  grossSales: Decimal
  saleDeductions: Decimal
  netSales: Decimal
  costOfGoods: Decimal
  farmerDeductions: Decimal
  approvedDeductions: Decimal
  expensesByCategory: { category: ExpenseCategory; amount: Decimal }[]
  expenses: Decimal
  stockAdjustments: Decimal
  profit: Decimal
  saleCount: number
}

export function profitFor(from: string, to: string): Profit {
  const sold = sales.filter((s) => s.status === 'confirmed' && inRange(s.date, from, to))
  const bought = purchases.filter((p) => p.status === 'confirmed' && inRange(p.date, from, to))
  const exp = expenses.filter((e) => inRange(e.date, from, to))
  const categories = [...new Set(exp.map((e) => e.category))]
  const grossSales = sum(sold.map((s) => s.grossAmount))
  const saleDeductions = sum(sold.map((s) => s.invoiceDeductions))
  const netSales = grossSales.minus(saleDeductions)
  const costOfGoods = sum(sold.map((s) => s.costOfGoods))
  const farmerDeductions = sum(bought.map((p) => p.deductions))
  const approvedDeductions = sum(deductionRequests.filter((d) => d.status === 'approved' && inRange(d.date, from, to)).map((d) => d.amount))
  const expensesByCategory = categories.map((category) => ({ category, amount: sum(exp.filter((e) => e.category === category).map((e) => e.amount)) }))
    .sort((a, b) => b.amount.comparedTo(a.amount))
  const expenseTotal = sum(exp.map((e) => e.amount))
  const stockAdjustments = sum(stockMovements.filter((m) => m.type === 'adjustment' && inRange(m.date, from, to)).map((m) => m.value))
  return {
    grossSales, saleDeductions, netSales, costOfGoods, farmerDeductions, approvedDeductions, expensesByCategory, expenses: expenseTotal, stockAdjustments,
    profit: netSales.minus(costOfGoods).plus(farmerDeductions).plus(approvedDeductions).minus(expenseTotal).plus(stockAdjustments),
    saleCount: sold.length,
  }
}

/** PRD 17.3: profit must say when it rests on incomplete data. */
export const dataWarnings = {
  estimatedOpeningStock: openingStock.filter((o) => o.costEstimated),
}

// ------------------------------------------------------------------ financial position (PRD 19.6)
export type Position = {
  asOf: string
  cash: { id: string; name: string; balance: Decimal }[]
  cashTotal: Decimal
  stockValue: Decimal
  notReceivedValue: Decimal
  clientReceivables: Decimal
  farmerAdvances: Decimal
  assets: Decimal
  farmerPayables: Decimal
  clientAdvances: Decimal
  unpaidExpenses: Decimal
  liabilities: Decimal
  ownerAdded: Decimal
  ownerWithdrawn: Decimal
  openingNet: Decimal
  profitToDate: Decimal
  ownerSide: Decimal
}

const balanceAsOf = (entries: { date: string; change: Decimal }[], asOf: string) => sum(entries.filter((e) => e.date <= asOf).map((e) => e.change))

/** Starting net position on the go-live date (PRD 16.3): opening assets less opening dues. */
export const openingNet = {
  cash: sum(moneyAccounts.map((a) => new Decimal(a.openingBalance))),
  stock: sum(stockMovements.filter((m) => m.type === 'opening').map((m) => m.value)),
  clients: sum(openingPartyBalances.filter((o) => o.kind === 'client').map((o) => new Decimal(o.amount))),
  farmers: sum(openingPartyBalances.filter((o) => o.kind === 'farmer').map((o) => new Decimal(o.amount))),
  expenses: ZERO,
  get total() { return this.cash.plus(this.stock).plus(this.clients).minus(this.farmers).minus(this.expenses) },
}

export function positionAsOf(asOf: string): Position {
  const cash = moneyAccounts.map((a) => ({ id: a.id, name: a.name, balance: accountBook(a.id).filter((e) => e.date <= asOf).at(-1)?.balance ?? ZERO }))
  const cashTotal = sum(cash.map((c) => c.balance))
  const stockValue = sum(stockMovements.filter((m) => m.date <= asOf).map((m) => m.value))
  const notReceivedValue = sum(purchases.filter((p) => p.status === 'confirmed' && p.stockStatus !== 'received' && p.date <= asOf).map((p) => p.grossAmount))
  const farmerBalances = farmers.map((f) => balanceAsOf(farmerLedger(f.id), asOf))
  const clientBalances = clients.map((c) => balanceAsOf(clientLedger(c.id), asOf))
  const clientReceivables = sum(clientBalances.filter((b) => b.gt(0)))
  const farmerAdvances = sum(farmerBalances.filter((b) => b.lt(0)).map((b) => b.abs()))
  const farmerPayables = sum(farmerBalances.filter((b) => b.gt(0)))
  const clientAdvances = sum(clientBalances.filter((b) => b.lt(0)).map((b) => b.abs()))
  const unpaidExpenses = sum(expenses.filter((e) => e.date <= asOf && (!e.payment || e.payment.date > asOf)).map((e) => e.amount))
  const owner = ownerEntries.filter((o) => o.date <= asOf)
  const ownerAdded = sum(owner.filter((o) => o.kind === 'owner_add').map((o) => o.amount))
  const ownerWithdrawn = sum(owner.filter((o) => o.kind === 'owner_withdraw').map((o) => o.amount))
  const profitToDate = profitFor(GO_LIVE, asOf).profit
  const assets = cashTotal.plus(stockValue).plus(notReceivedValue).plus(clientReceivables).plus(farmerAdvances)
  const liabilities = farmerPayables.plus(clientAdvances).plus(unpaidExpenses)
  return {
    asOf, cash, cashTotal, stockValue, notReceivedValue, clientReceivables, farmerAdvances, assets,
    farmerPayables, clientAdvances, unpaidExpenses, liabilities,
    ownerAdded, ownerWithdrawn, openingNet: openingNet.total, profitToDate,
    ownerSide: openingNet.total.plus(ownerAdded).minus(ownerWithdrawn).plus(profitToDate),
  }
}
