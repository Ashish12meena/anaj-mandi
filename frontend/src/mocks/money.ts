/**
 * STATIC DESIGN DATA - expenses, owner entries, transfers and the cash / bank books (PRD 13, 15).
 *
 * This is record-keeping only: the app is not linked to any bank. An account balance is the
 * opening balance plus every recorded entry - farmer payments (out), client receipts (in), paid
 * expenses (out), owner additions / withdrawals and transfers. Purchases and sales by themselves
 * never change money (PRD 13.3).
 *
 * Firm-paid charge lines on confirmed purchases and sales create their expense automatically
 * (PRD 15.4); they are listed with their source and are never entered again.
 */
import Decimal from 'decimal.js'
import { clients, farmers, firms, moneyAccounts } from './data'
import { farmerPayments, purchases } from './transactions'
import { clientReceipts, sales } from './stock'

const ZERO = new Decimal(0)

export const EXPENSE_CATEGORIES = ['labour', 'transport', 'loading', 'mandi_fee', 'weighment', 'bags', 'rent', 'salary', 'electricity', 'misc'] as const
export type ExpenseCategory = (typeof EXPENSE_CATEGORIES)[number]
export type PaymentMode = 'cash' | 'upi' | 'neft_rtgs' | 'cheque'

// ------------------------------------------------------------------ expenses (PRD 15)
export type Expense = {
  id: string
  expenseNo: string
  date: string
  category: ExpenseCategory
  amount: Decimal
  payee?: string
  description?: string
  /** null = unpaid (PRD 15.3): it appears in "Unpaid expenses" and money is unchanged. */
  payment: { date: string; accountId: string; mode: PaymentMode; reference?: string } | null
  /** Created automatically from a firm-paid charge line (PRD 15.4). */
  source?: { kind: 'purchase' | 'sale'; id: string; ref: string; charge: string }
  createdBy: string
}

type ExpenseInput = Omit<Expense, 'expenseNo'>

const manual: ExpenseInput[] = [
  { id: 'e1', date: '2026-11-03', category: 'rent', amount: new Decimal('15000'), payee: 'Jagdish Rai (godown owner)', description: 'Highway godown rent, November', payment: { date: '2026-11-03', accountId: 'a2', mode: 'neft_rtgs', reference: 'UTR 612000101' }, createdBy: 'Ramesh Kumar' },
  { id: 'e2', date: '2026-11-07', category: 'salary', amount: new Decimal('12000'), payee: 'Munshi - Harpal Singh', description: 'Salary, October', payment: { date: '2026-11-07', accountId: 'a2', mode: 'neft_rtgs', reference: 'UTR 612000233' }, createdBy: 'Ramesh Kumar' },
  { id: 'e3', date: '2026-11-16', category: 'mandi_fee', amount: new Decimal('6400'), payee: 'Market Committee, Khanna', description: 'Market fee 1-15 Nov (deducted from farmers on their bills, now paid by the firm)', payment: { date: '2026-11-16', accountId: 'a2', mode: 'cheque', reference: 'Chq 004512' }, createdBy: 'Ramesh Kumar' },
  { id: 'e4', date: '2026-11-21', category: 'bags', amount: new Decimal('4500'), payee: 'Goyal Bardana Store', description: '150 jute bags', payment: null, createdBy: 'Sunil (staff)' },
  { id: 'e5', date: '2026-11-26', category: 'electricity', amount: new Decimal('2850'), payee: 'PSPCL', description: 'Main godown, bill no. 3318-22', payment: null, createdBy: 'Sunil (staff)' },
  { id: 'e6', date: '2026-11-28', category: 'labour', amount: new Decimal('3200'), payee: 'Hamali - Ram Lal', description: 'Unloading and stacking, 2 days', payment: { date: '2026-11-28', accountId: 'a1', mode: 'cash' }, createdBy: 'Sunil (staff)' },
  { id: 'e7', date: '2026-11-29', category: 'misc', amount: new Decimal('350'), payee: 'Tea stall', payment: { date: '2026-11-29', accountId: 'a1', mode: 'cash' }, createdBy: 'Sunil (staff)' },
]

/** Older automatic expenses are already paid; the most recent are still unpaid. */
const PAID_UP_TO = '2026-11-25'

const fromPurchases: ExpenseInput[] = purchases.filter((p) => p.status === 'confirmed').flatMap((p) =>
  p.preview.firmLines.filter((l) => !l.removed && l.final.gt(0)).map((l) => ({
    id: `e-${p.id}-${l.rule.id}`, date: p.date, category: (l.rule.expenseCategory ?? 'misc') as ExpenseCategory, amount: l.final,
    payee: 'Mandi weighbridge', payment: p.date <= PAID_UP_TO ? { date: p.date, accountId: 'a1', mode: 'cash' as const } : null,
    source: { kind: 'purchase' as const, id: p.id, ref: p.billNo!, charge: l.rule.nameEn }, createdBy: p.confirmedBy ?? p.createdBy,
  })))

const fromSales: ExpenseInput[] = sales.filter((s) => s.status === 'confirmed').flatMap((s) =>
  s.preview.firmLines.filter((l) => !l.removed && l.final.gt(0)).map((l) => ({
    id: `e-${s.id}-${l.rule.id}`, date: s.date, category: (l.rule.expenseCategory ?? 'misc') as ExpenseCategory, amount: l.final,
    payee: 'Sandhu Transport', payment: s.date <= PAID_UP_TO ? { date: s.date, accountId: 'a2', mode: 'upi' as const, reference: 'UPI 33019' } : null,
    source: { kind: 'sale' as const, id: s.id, ref: s.saleNo!, charge: l.rule.nameEn }, createdBy: s.confirmedBy ?? s.createdBy,
  })))

export const expenses: Expense[] = [...manual, ...fromPurchases, ...fromSales]
  .sort((a, b) => a.date.localeCompare(b.date) || a.id.localeCompare(b.id))
  .map((e, i) => ({ ...e, expenseNo: `EXP/2026-27/${String(41 + i).padStart(4, '0')}` }))
  .reverse()

export const findExpense = (id: string) => expenses.find((e) => e.id === id)
export const unpaidExpenses = expenses.filter((e) => !e.payment)
/** Automatic expenses already recorded for a purchase or sale - used to stop double entry. */
export const expensesForSource = (kind: 'purchase' | 'sale', id: string) => expenses.filter((e) => e.source?.kind === kind && e.source.id === id)

// ------------------------------------------------------------------ owner entries and transfers (PRD 13.3)
export type OwnerEntry = { id: string; voucherNo: string; date: string; kind: 'owner_add' | 'owner_withdraw'; accountId: string; amount: Decimal; note: string }
export const ownerEntries: OwnerEntry[] = [
  { id: 'oe1', voucherNo: 'OWN/2026-27/0006', date: '2026-11-05', kind: 'owner_add', accountId: 'a2', amount: new Decimal('200000'), note: 'Capital for the paddy season' },
  { id: 'oe2', voucherNo: 'OWN/2026-27/0007', date: '2026-11-20', kind: 'owner_withdraw', accountId: 'a1', amount: new Decimal('25000'), note: 'Household expenses' },
]

export type AccountTransfer = { id: string; voucherNo: string; date: string; fromAccountId: string; toAccountId: string; amount: Decimal; note: string }
export const accountTransfers: AccountTransfer[] = [
  { id: 'tf1', voucherNo: 'TRF/2026-27/0011', date: '2026-11-19', fromAccountId: 'a2', toAccountId: 'a1', amount: new Decimal('100000'), note: 'Cash drawn from bank for farmer payments' },
]

// ------------------------------------------------------------------ cash / bank books
export type BookEntryKind = 'opening' | 'farmer_payment' | 'client_receipt' | 'expense' | 'owner_add' | 'owner_withdraw' | 'transfer_in' | 'transfer_out'
export type BookEntry = { date: string; kind: BookEntryKind; voucherNo: string; detail: string; to?: string; change: Decimal; balance: Decimal }

const farmerName = (id: string) => farmers.find((f) => f.id === id)?.name ?? ''
const clientName = (id: string) => clients.find((c) => c.id === id)?.name ?? ''
const accountLabel = (id: string) => moneyAccounts.find((a) => a.id === id)?.name ?? ''

/** All entries of one account, oldest first, with the running balance after each. */
export function accountBook(accountId: string): BookEntry[] {
  const account = moneyAccounts.find((a) => a.id === accountId)
  if (!account) return []
  const raw: Omit<BookEntry, 'balance'>[] = [
    { date: firms[0].goLiveDate, kind: 'opening', voucherNo: '', detail: '', change: new Decimal(account.openingBalance) },
    ...clientReceipts.filter((r) => r.accountId === accountId).map((r) => ({ date: r.date, kind: 'client_receipt' as const, voucherNo: r.voucherNo, detail: clientName(r.clientId), to: `/clients/${r.clientId}?tab=receipts`, change: r.amount })),
    ...ownerEntries.filter((o) => o.accountId === accountId).map((o) => ({ date: o.date, kind: o.kind, voucherNo: o.voucherNo, detail: o.note, change: o.kind === 'owner_add' ? o.amount : o.amount.neg() })),
    ...accountTransfers.filter((x) => x.toAccountId === accountId).map((x) => ({ date: x.date, kind: 'transfer_in' as const, voucherNo: x.voucherNo, detail: accountLabel(x.fromAccountId), change: x.amount })),
    ...accountTransfers.filter((x) => x.fromAccountId === accountId).map((x) => ({ date: x.date, kind: 'transfer_out' as const, voucherNo: x.voucherNo, detail: accountLabel(x.toAccountId), change: x.amount.neg() })),
    ...farmerPayments.filter((p) => p.accountId === accountId).map((p) => ({ date: p.date, kind: 'farmer_payment' as const, voucherNo: p.voucherNo, detail: farmerName(p.farmerId), to: `/farmers/${p.farmerId}?tab=payments`, change: p.amount.neg() })),
    ...expenses.filter((e) => e.payment?.accountId === accountId).map((e) => ({ date: e.payment!.date, kind: 'expense' as const, voucherNo: e.expenseNo, detail: e.payee ?? '', to: `/expenses?q=${encodeURIComponent(e.expenseNo)}`, change: e.amount.neg() })),
  ]
  // Same day: money in before money out, so a day's balance is not shown dipping needlessly.
  raw.sort((a, b) => a.date.localeCompare(b.date) || Number(a.change.isNegative()) - Number(b.change.isNegative()))
  let balance = ZERO
  return raw.map((e) => { balance = balance.plus(e.change); return { ...e, balance } })
}

export const accountBalance = (accountId: string) => accountBook(accountId).at(-1)?.balance ?? ZERO
export const accountsWithBalance = moneyAccounts.map((a) => ({ ...a, balance: accountBalance(a.id) }))
export const totalMoney = accountsWithBalance.reduce((s, a) => s.plus(a.balance), ZERO)

/** Next voucher numbers shown in the design preview (the server assigns the real ones). */
export const nextVoucher = { farmerPayment: `PAY/2026-27/${String(211 + farmerPayments.length).padStart(4, '0')}`, clientReceipt: 'RCT/2026-27/0078', expense: `EXP/2026-27/${String(41 + expenses.length).padStart(4, '0')}` }
