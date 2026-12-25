import type Decimal from 'decimal.js'
import type { TFunction } from 'i18next'
import { pickName } from '@/i18n'
import type { PurchaseRecord } from '@/features/purchases/purchases'
import type { SaleRecord } from '@/features/sales/sales'
import type { MoneyRow } from '@/features/payments/partyMoneyData'
import type { Deduction } from '@/features/deductions/deductions'
import { categoryName, type ExpenseRow } from '@/features/expenses/expenses'
import type { Holding, MovementRow } from '@/features/stock/stock'
import type { Book } from '@/features/cash-bank/cashBook'
import type { StatementEntry } from '@/features/parties/PartyStatement'
import type { BalanceWords } from '@/features/parties/PartyBalance'
import { OPENING_REF } from '@/features/payments/partyMoney'
import { toGrid, type Grid } from './grid'

/**
 * The columns of each register's file (docs/boli-parchi-and-export-plan.md). Weights in kg, money in rupees,
 * both exact. Cancelled records and drafts are listed with their status and left out of the totals.
 */
type Named = { name_en: string; name_hi: string | null } | null
const inKg = (t: TFunction, label: string) => `${label} (${t('common.kg')})`
/** Weights and bags are added up only when every row is the same crop: wheat and paddy are never summed (guideline 2). */
export const sameCrop = (crops: (string | undefined)[]) => new Set(crops).size === 1
const inRupees = (label: string) => `${label} (₹)`

export function purchaseGrid(t: TFunction, language: string, rows: PurchaseRecord[]): Grid {
  const named = (n: Named) => (n ? pickName(n, language) : '')
  const confirmed = (p: PurchaseRecord) => p.status === 'confirmed'
  const oneCrop = sameCrop(rows.filter(confirmed).map((r) => r.crop?.id))
  return toGrid<PurchaseRecord>([
    { header: t('purchases.columns.date'), type: 'date', value: (p) => p.date },
    { header: t('purchases.columns.billNo'), value: (p) => p.billNo },
    { header: t('purchases.columns.parchi'), value: (p) => p.details.lotRef },
    { header: t('purchases.columns.farmer'), value: (p) => p.farmer?.name },
    { header: t('farmers.columns.village'), value: (p) => p.farmer?.village },
    { header: t('purchases.filters.mandi'), value: (p) => named(p.mandi) },
    { header: t('purchases.columns.crop'), value: (p) => named(p.crop) },
    { header: t('export.columns.variety'), value: (p) => p.details.variety },
    { header: t('export.columns.bags'), type: 'count', total: oneCrop, value: (p) => p.bagCount },
    { header: inKg(t, t('export.columns.grossWeight')), type: 'kg', total: oneCrop, value: (p) => p.preview.grossWeight?.value },
    { header: inKg(t, t('export.columns.weightDeduction')), type: 'kg', total: oneCrop, value: (p) => p.preview.weightDeduction?.value },
    { header: inKg(t, t('purchases.columns.netWeight')), type: 'kg', total: oneCrop, value: (p) => p.netWeightKg },
    { header: inRupees(t('purchases.columns.rate')), type: 'money', value: (p) => p.rate },
    { header: t('export.columns.rateUnit'), value: (p) => (p.rate ? t(`export.rateUnits.${p.rateUnit}`) : '') },
    { header: inRupees(t('purchases.columns.gross')), type: 'money', total: true, value: (p) => p.grossAmount },
    { header: inRupees(t('export.columns.farmerDeductions')), type: 'money', total: true, value: (p) => p.deductions },
    { header: inRupees(t('purchases.columns.netPayable')), type: 'money', total: true, value: (p) => p.netPayable },
    { header: inRupees(t('export.columns.outstanding')), type: 'money', total: true, value: (p) => (confirmed(p) ? p.outstanding : null) },
    { header: t('purchases.columns.payment'), value: (p) => (confirmed(p) ? t(`status.payment.${p.paymentStatus}`) : '') },
    { header: t('purchases.columns.stock'), value: (p) => (confirmed(p) ? t(`status.stock.${p.stockStatus}`) : '') },
    { header: t('export.columns.billStatus'), value: (p) => t(`status.document.${p.status}`) },
  ], rows, confirmed)
}

export function saleGrid(t: TFunction, language: string, rows: SaleRecord[]): Grid {
  const confirmed = (s: SaleRecord) => s.status === 'confirmed'
  const oneCrop = sameCrop(rows.filter(confirmed).map((r) => r.crop?.id))
  return toGrid<SaleRecord>([
    { header: t('sales.columns.date'), type: 'date', value: (s) => s.date },
    { header: t('sales.columns.billNo'), value: (s) => s.saleNo },
    { header: t('sales.columns.client'), value: (s) => s.client?.name },
    { header: t('clients.columns.place'), value: (s) => s.client?.village },
    { header: t('sales.columns.crop'), value: (s) => (s.crop ? pickName(s.crop, language) : '') },
    { header: t('sales.filters.godown'), value: (s) => s.godown?.name },
    { header: t('export.columns.bags'), type: 'count', total: oneCrop, value: (s) => s.bagCount },
    { header: inKg(t, t('sales.columns.quantity')), type: 'kg', total: oneCrop, value: (s) => s.quantity },
    { header: inRupees(t('sales.columns.rate')), type: 'money', value: (s) => s.rate },
    { header: t('export.columns.rateUnit'), value: (s) => (s.rate ? t(`export.rateUnits.${s.rateUnit}`) : '') },
    { header: inRupees(t('sales.columns.gross')), type: 'money', total: true, value: (s) => s.grossAmount },
    { header: inRupees(t('sales.columns.deductions')), type: 'money', total: true, value: (s) => s.invoiceDeductions },
    { header: inRupees(t('sales.columns.receivable')), type: 'money', total: true, value: (s) => s.netReceivable },
    { header: inRupees(t('export.columns.outstanding')), type: 'money', total: true, value: (s) => (confirmed(s) ? s.outstanding : null) },
    { header: inRupees(t('sales.columns.margin')), type: 'money', total: true, value: (s) => (confirmed(s) ? s.margin : null) },
    { header: t('sales.columns.payment'), value: (s) => (confirmed(s) ? t(`status.receipt.${s.paymentStatus}`) : '') },
    { header: t('export.columns.billStatus'), value: (s) => t(`status.document.${s.status}`) },
  ], rows, confirmed)
}

export function partyMoneyGrid(t: TFunction, ns: 'farmerPayments' | 'clientReceipts', rows: MoneyRow[]): Grid {
  return toGrid<MoneyRow>([
    { header: t(`${ns}.columns.date`), type: 'date', value: (r) => r.date },
    { header: t(`${ns}.columns.voucher`), value: (r) => r.voucherNo },
    { header: t(`${ns}.columns.party`), value: (r) => r.party.name },
    { header: t(`${ns}.columns.mode`), value: (r) => t(`farmerDetail.modes.${r.mode}`) },
    { header: t('export.columns.reference'), value: (r) => r.reference },
    { header: t(`${ns}.columns.account`), value: (r) => r.account?.name },
    { header: t(`${ns}.columns.appliedTo`),
      value: (r) => r.allocations.map((a) => `${a.ref === OPENING_REF ? t('openingBalances.item') : a.ref}: ${a.amount.toFixed(2)}`).join('; ') },
    { header: inRupees(t('export.columns.advance')), type: 'money', total: true, value: (r) => (r.cancelled || r.advance.isZero() ? null : r.advance) },
    { header: inRupees(t(`${ns}.columns.amount`)), type: 'money', total: true, value: (r) => r.amount },
    { header: t('export.columns.status'), value: (r) => t(`export.statuses.${r.cancelled ? 'cancelled' : 'active'}`) },
    { header: t('export.columns.cancelReason'), value: (r) => r.cancelReason },
  ], rows, (r) => !r.cancelled)
}

export function deductionGrid(t: TFunction, rows: Deduction[]): Grid {
  return toGrid<Deduction>([
    { header: t('deductions.columns.date'), type: 'date', value: (d) => d.date },
    { header: t('deductions.columns.farmer'), value: (d) => d.farmer?.name },
    { header: t('deductions.columns.purchase'), value: (d) => d.purchase?.number },
    { header: t('deductions.columns.reason'), value: (d) => d.reason },
    { header: t('deductions.columns.requestedBy'), value: (d) => d.requestedBy },
    { header: t('reports.columns.decidedBy'), value: (d) => d.decidedBy },
    // Pending, approved and rejected together add up to nothing useful: no total
    { header: inRupees(t('deductions.columns.amount')), type: 'money', value: (d) => d.amount },
    { header: t('deductions.columns.status'), value: (d) => t(`farmerDetail.deductionStatus.${d.status}`) },
  ], rows)
}

export function expenseGrid(t: TFunction, language: string, rows: ExpenseRow[]): Grid {
  return toGrid<ExpenseRow>([
    { header: t('expenses.columns.date'), type: 'date', value: (e) => e.date },
    { header: t('expenses.columns.number'), value: (e) => e.voucherNo },
    { header: t('expenses.columns.category'), value: (e) => categoryName(t, language, e.category) },
    { header: t('expenses.columns.payee'), value: (e) => e.payee },
    { header: t('export.columns.description'), value: (e) => e.description },
    { header: t('expenses.columns.source'), value: (e) => e.purchase?.number ?? e.sale?.number ?? e.godown?.name },
    { header: t('expenses.columns.account'), value: (e) => e.payment?.account?.name },
    { header: t('farmerPayments.columns.mode'), value: (e) => (e.payment ? t(`farmerDetail.modes.${e.payment.mode}`) : '') },
    { header: t('export.columns.reference'), value: (e) => e.payment?.reference },
    { header: t('export.columns.paidOn'), type: 'date', value: (e) => e.payment?.date },
    { header: inRupees(t('expenses.columns.amount')), type: 'money', total: true, value: (e) => e.amount },
    { header: t('expenses.columns.status'), value: (e) => t(`expenses.statuses.${e.cancelled ? 'cancelled' : e.payment ? 'paid' : 'unpaid'}`) },
    { header: t('export.columns.cancelReason'), value: (e) => e.cancelReason },
  ], rows, (e) => !e.cancelled)
}

export function stockGrid(t: TFunction, language: string, rows: Holding[]): Grid {
  const oneCrop = sameCrop(rows.map((r) => r.crop.id))
  return toGrid<Holding>([
    { header: t('stock.columns.godown'), value: (h) => h.godown.name },
    { header: t('stock.columns.crop'), value: (h) => pickName(h.crop, language) },
    { header: inKg(t, t('stock.columns.quantity')), type: 'kg', total: oneCrop, value: (h) => h.kg },
    { header: t('export.columns.bags'), type: 'count', total: oneCrop, value: (h) => h.bags },
    { header: inRupees(t('stock.columns.avgCost')), type: 'money', value: (h) => h.avgCostPerKg },
    { header: inRupees(t('stock.columns.value')), type: 'money', total: true, value: (h) => h.value },
  ], rows)
}

/** `source`: what made the movement, as the register words it. Quantities and bags out are negative in "bags". */
export function movementGrid(t: TFunction, language: string, rows: MovementRow[], source: (m: MovementRow) => string): Grid {
  const weighed = (m: MovementRow) => m.source !== 'bag_correction'
  return toGrid<MovementRow>([
    { header: t('movements.columns.date'), type: 'date', value: (m) => m.date },
    { header: t('movements.columns.type'), value: (m) => t(`movements.types.${m.type}`) },
    { header: t('movements.columns.ref'), value: source },
    { header: t('movements.columns.godown'), value: (m) => m.godown.name },
    { header: t('movements.columns.crop'), value: (m) => pickName(m.crop, language) },
    { header: inKg(t, t('movements.columns.in')), type: 'kg', value: (m) => (m.kg.gt(0) ? m.kg : null) },
    { header: inKg(t, t('movements.columns.out')), type: 'kg', value: (m) => (m.kg.lt(0) ? m.kg.abs() : null) },
    { header: t('export.columns.bagsSigned'), type: 'count', value: (m) => m.bags },
    { header: inRupees(t('movements.columns.cost')), type: 'money', value: (m) => (weighed(m) ? m.costPerKg : null) },
    { header: inRupees(t('movements.columns.value')), type: 'money', value: (m) => (weighed(m) ? m.value : null) },
    { header: inKg(t, t('movements.columns.balance')), type: 'kg', value: (m) => m.balanceKg },
  ], rows)
}

type BookLine = { date: string; voucher: string; entry: string; detail: string; change: Book['opening'] | null; balance: Book['opening']; note: string }

/** One account's book: the balance brought forward, each entry, the closing balance. */
export function cashBookGrid(t: TFunction, book: Book, from: string, to: string): Grid {
  const lines: BookLine[] = [
    ...(from ? [{ date: from, voucher: '', entry: t('cashBank.periodOpening'), detail: '', change: null, balance: book.opening, note: '' }] : []),
    ...book.entries.map((e) => ({ date: e.date, voucher: e.voucherNo, entry: t(`cashBank.kinds.${e.kind}`), detail: e.detail, change: e.change,
      balance: e.balance, note: e.reversal ? t('cashBank.reversal') : e.recordCancelled ? t('cashBank.cancelledBadge') : '' })),
    { date: to, voucher: '', entry: t('cashBank.closing'), detail: '', change: null, balance: book.closing, note: '' },
  ]
  return toGrid<BookLine>([
    { header: t('cashBank.columns.date'), type: 'date', value: (l) => l.date },
    { header: t('cashBank.columns.voucher'), value: (l) => l.voucher },
    { header: t('cashBank.columns.entry'), value: (l) => l.entry },
    { header: t('cashBank.columns.detail'), value: (l) => l.detail },
    { header: t('export.columns.status'), value: (l) => l.note },
    { header: inRupees(t('cashBank.columns.in')), type: 'money', total: true, value: (l) => (l.change?.gt(0) ? l.change : null) },
    { header: inRupees(t('cashBank.columns.out')), type: 'money', total: true, value: (l) => (l.change?.lt(0) ? l.change.abs() : null) },
    { header: inRupees(t('cashBank.columns.balance')), type: 'money', value: (l) => l.balance },
  ], lines)
}

type Statement = { from: string; to: string; opening: Decimal; closing: Decimal; rows: { entry: StatementEntry; balance: Decimal }[] }
type StatementLine = { date: string; label: string; ref: string; parchi?: string; change: Decimal | null; balance: Decimal }

/** A farmer's or client's account for the dates shown, as printed: opening, entries, closing. */
export function statementGrid(t: TFunction, s: Statement, words: BalanceWords & { increase: string; decrease: string }): Grid {
  const lines: StatementLine[] = [
    { date: s.from, label: t('farmerDetail.opening'), ref: '', change: null, balance: s.opening },
    ...s.rows.map(({ entry, balance }) => ({ ...entry, balance })),
    { date: s.to, label: t('farmerDetail.closing'), ref: '', change: null, balance: s.closing },
  ]
  return toGrid<StatementLine>([
    { header: t('farmerDetail.columns.date'), type: 'date', value: (l) => l.date },
    { header: t('farmerDetail.columns.entry'), value: (l) => l.label },
    { header: t('farmerDetail.columns.ref'), value: (l) => l.ref },
    { header: t('purchases.columns.parchi'), value: (l) => l.parchi },
    { header: inRupees(words.increase), type: 'money', total: true, value: (l) => (l.change?.gt(0) ? l.change : null) },
    { header: inRupees(words.decrease), type: 'money', total: true, value: (l) => (l.change?.lt(0) ? l.change.abs() : null) },
    { header: inRupees(t('farmerDetail.columns.balance')), type: 'money', value: (l) => l.balance.abs() },
    { header: t('export.columns.balanceMeans'),
      value: (l) => (l.balance.isZero() ? words.settled : l.balance.gt(0) ? words.positive : words.negative) },
  ], lines)
}
