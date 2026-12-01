/**
 * STATIC DESIGN DATA - dashboard figures, all calculated from the other mock files so the
 * dashboard always agrees with the registers. Each figure stays separate (guideline 8.1).
 */
import Decimal from 'decimal.js'
import { farmers, TODAY } from './data'
import { deductionRequests, farmerBalance, farmerPayments, purchases } from './transactions'
import { clientReceipts, clientsWithBalance, sales, stockBalances } from './stock'
import { accountsWithBalance, expenses, totalMoney, unpaidExpenses } from './money'

const ZERO = new Decimal(0)
const sum = (ds: Decimal[]) => ds.reduce((s, d) => s.plus(d), ZERO)

const farmerBalances = farmers.map((f) => farmerBalance(f.id))
const purchasesToday = purchases.filter((p) => p.date === TODAY && p.status === 'confirmed')
const salesToday = sales.filter((s) => s.date === TODAY && s.status === 'confirmed')

const cropIds = [...new Set(stockBalances.map((b) => b.cropId))]

export const dashboard = {
  purchasesToday: { count: purchasesToday.length, netWeightKg: sum(purchasesToday.map((p) => p.netWeightKg)), amount: sum(purchasesToday.map((p) => p.netPayable)) },
  salesToday: { count: salesToday.length, netWeightKg: sum(salesToday.map((s) => s.quantity)), amount: sum(salesToday.map((s) => s.netReceivable)) },
  farmerOutstanding: sum(farmerBalances.filter((b) => b.gt(0))),
  farmerAdvances: sum(farmerBalances.filter((b) => b.lt(0)).map((b) => b.abs())),
  clientReceivable: sum(clientsWithBalance.map((c) => c.balance).filter((b) => b.gt(0))),
  clientAdvances: sum(clientsWithBalance.map((c) => c.balance).filter((b) => b.lt(0)).map((b) => b.abs())),
  stockByCrop: cropIds.map((cropId) => {
    const rows = stockBalances.filter((b) => b.cropId === cropId)
    return { cropId, kg: sum(rows.map((r) => r.kg)), value: sum(rows.map((r) => r.value)) }
  }),
  unpaidExpenses: { count: unpaidExpenses.length, amount: sum(unpaidExpenses.map((e) => e.amount)) },
  accounts: accountsWithBalance.filter((a) => a.active),
  totalMoney,
  pendingApprovals: deductionRequests.filter((d) => d.status === 'pending').length,
}

export type RecentTransaction = { id: string; date: string; kind: 'purchase' | 'sale' | 'farmer_payment' | 'client_receipt' | 'expense'; number: string; party: string; amount: Decimal; to?: string }

const farmerName = (id: string) => farmers.find((f) => f.id === id)?.name ?? ''
const clientName = (id: string) => clientsWithBalance.find((c) => c.id === id)?.name ?? ''

export const recentTransactions: RecentTransaction[] = [
  ...purchases.filter((p) => p.status === 'confirmed').map((p) => ({ id: p.id, date: p.date, kind: 'purchase' as const, number: p.billNo!, party: farmerName(p.farmerId), amount: p.netPayable, to: `/purchases/${p.id}` })),
  ...sales.filter((s) => s.status === 'confirmed').map((s) => ({ id: s.id, date: s.date, kind: 'sale' as const, number: s.saleNo!, party: clientName(s.clientId), amount: s.netReceivable, to: `/sales/${s.id}` })),
  ...farmerPayments.map((p) => ({ id: p.id, date: p.date, kind: 'farmer_payment' as const, number: p.voucherNo, party: farmerName(p.farmerId), amount: p.amount, to: `/farmers/${p.farmerId}` })),
  ...clientReceipts.map((r) => ({ id: r.id, date: r.date, kind: 'client_receipt' as const, number: r.voucherNo, party: clientName(r.clientId), amount: r.amount, to: `/clients/${r.clientId}` })),
  ...expenses.filter((e) => !e.source).map((e) => ({ id: e.id, date: e.date, kind: 'expense' as const, number: e.expenseNo, party: e.payee ?? '', amount: e.amount, to: `/expenses?q=${encodeURIComponent(e.expenseNo)}` })),
].sort((a, b) => b.date.localeCompare(a.date)).slice(0, 8)
