import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import type { TFunction } from 'i18next'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { pickName } from '@/i18n'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { moneyAccounts as sampleAccounts } from '@/mocks/data'
import { EXPENSE_CATEGORIES, expenses as sampleExpenses } from '@/mocks/money'

/**
 * Expenses (PRD 15), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/expenses (the register, paged, with totals), GET /api/v1/expense-categories,
 *   POST /api/v1/expenses (paid now or unpaid), POST /api/v1/expenses/{id}/pay (an unpaid one, in
 *   full) and POST /api/v1/expenses/{id}/cancel (owner only).
 * - Demo: the sample expenses; nothing is stored.
 */

export type CategoryKey = (typeof EXPENSE_CATEGORIES)[number]
export type PaymentMode = 'cash' | 'upi' | 'neft_rtgs' | 'cheque' | 'other'
export const PAYMENT_MODES: PaymentMode[] = ['cash', 'upi', 'neft_rtgs', 'cheque', 'other']

/** `name_en` / `name_hi` so `pickName` reads it; the seeded ones carry their key and are translated. */
export type ExpenseCategory = { id: string; name_en: string; name_hi: string | null; systemKey: CategoryKey | null; isActive: boolean }

export type ExpenseRow = {
  id: string
  voucherNo: string
  date: string
  category: ExpenseCategory
  amount: Decimal
  payee: string
  description: string
  /** Null while unpaid. */
  payment: { voucherNo: string; date: string; account: { id: string; name: string } | null; mode: PaymentMode; reference: string } | null
  purchase: { id: string; number: string } | null
  sale: { id: string; number: string } | null
  godown: { id: string; name: string } | null
  /** Made from a charge the firm paid on the purchase or sale (PRD 15.4): cancelled with that bill. */
  fromBill: boolean
  cancelled: boolean
  cancelReason: string
}

export type ExpenseState = '' | 'paid' | 'unpaid' | 'cancelled'
export type ExpenseFilters = { from: string; to: string; category: string; q: string; state: string; account: string }
/** Totals are over everything that matches, not only this page. */
export type ExpenseList = { items: ExpenseRow[]; total: number; totalAmount: Decimal; unpaidAmount: Decimal; unpaidCount: number }

export type ExpenseInput = {
  date: string; categoryId: string; amount: string; payee: string; paidNow: boolean; accountId: string; mode: PaymentMode
  reference: string; related: { kind: 'purchase' | 'sale'; id: string } | null; godownId: string; description: string
}
export type PayInput = { date: string; accountId: string; mode: PaymentMode; reference: string }

export const EXPENSES_PAGE_SIZE = 50

/** The category's name in the user's language. */
export function categoryName(t: TFunction, language: string, c: Pick<ExpenseCategory, 'systemKey' | 'name_en' | 'name_hi'>) {
  return c.systemKey ? t(`expenseCategory.${c.systemKey}`) : pickName(c, language)
}

/** The account's usual mode: cash for the cash book, a bank transfer otherwise. */
export const modeFor = (accountType: string | undefined): PaymentMode => (accountType === 'cash' ? 'cash' : 'neft_rtgs')

const keys = {
  list: (firmId: string | undefined, f: ExpenseFilters, page: number) => ['expenses', firmId, 'list', f, page] as const,
  categories: (firmId: string | undefined) => ['expenses', firmId, 'categories'] as const,
}

export function useExpenses(firmId: string | undefined, filters: ExpenseFilters, page: number) {
  return useQuery({
    queryKey: keys.list(firmId, filters, page),
    queryFn: () => source.list(filters, page, EXPENSES_PAGE_SIZE),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

/** Active and deactivated: a new expense offers the active ones; the filter offers all. */
export function useExpenseCategories(firmId: string | undefined) {
  return useQuery({ queryKey: keys.categories(firmId), queryFn: () => source.categories(), enabled: firmId !== undefined })
}

/** After money moves: the register, the account balances, and the bills that show their charges. */
async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all(['expenses', 'money-accounts', 'purchases', 'sales'].map((k) => queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  return value
}

/** Each takes an idempotency key (`newActionKey()`), made once per user action and sent again on a retry. */
/** Every expense that matches, for a file. */
export const loadAllExpenses = async (filters: ExpenseFilters) => (await source.list(filters, 'all', 0)).items

export const expensesApi = {
  /** Any member. Returns the voucher number. */
  record: (firmId: string, input: ExpenseInput, key: string) => changed(firmId, source.record(input, key)),
  /** Any member: an unpaid expense, in full. */
  pay: (firmId: string, id: string, input: PayInput, key: string) => changed(firmId, source.pay(id, input, key)),
  /** Owner only: the expense and its payment are undone. */
  cancel: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancel(id, reason, key)),
}

type Source = {
  list(f: ExpenseFilters, page: PageNo, size: number): Promise<ExpenseList>
  categories(): Promise<ExpenseCategory[]>
  record(input: ExpenseInput, key: string): Promise<string>
  pay(id: string, input: PayInput, key: string): Promise<void>
  cancel(id: string, reason: string, key: string): Promise<void>
}

const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

type CategoryWire = { id: string; nameEn: string; nameHi: string | null; systemKey: string | null; isActive?: boolean }
type ExpenseWire = {
  id: string; voucherNo: string; expenseDate: string; category: CategoryWire; amount: string; payeeName: string | null
  description: string | null; paymentStatus: 'PAID' | 'UNPAID'
  payment: { voucherNo: string; paymentDate: string; account: { id: string; name: string } | null; mode: string; reference: string | null } | null
  purchase: { id: string; number: string } | null; sale: { id: string; number: string } | null; godown: { id: string; name: string } | null
  fromBill: boolean; status: 'ACTIVE' | 'CANCELLED'; cancelReason: string | null
}

const category = (w: CategoryWire): ExpenseCategory => ({
  id: w.id, name_en: w.nameEn, name_hi: w.nameHi, systemKey: w.systemKey ? (w.systemKey.toLowerCase() as CategoryKey) : null,
  isActive: w.isActive ?? true,
})

const expense = (w: ExpenseWire): ExpenseRow => ({
  id: w.id, voucherNo: w.voucherNo, date: w.expenseDate, category: category(w.category), amount: new Decimal(w.amount),
  payee: w.payeeName ?? '', description: w.description ?? '',
  payment: w.payment && {
    voucherNo: w.payment.voucherNo, date: w.payment.paymentDate, account: w.payment.account,
    mode: w.payment.mode.toLowerCase() as PaymentMode, reference: w.payment.reference ?? '',
  },
  purchase: w.purchase, sale: w.sale, godown: w.godown, fromBill: w.fromBill, cancelled: w.status === 'CANCELLED',
  cancelReason: w.cancelReason ?? '',
})

const listQuery = (f: ExpenseFilters, page: PageNo, size: number) => {
  const p = pageParams(page, size)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.category) p.set('categoryId', f.category)
  if (f.q.trim()) p.set('q', f.q.trim())
  if (f.state) p.set('state', f.state.toUpperCase())
  if (f.account) p.set('accountId', f.account)
  return p.toString()
}

const backend: Source = {
  list: async (f, page, size) => {
    const w = await apiGet<{ items: ExpenseWire[]; total: number; totalAmount: string; unpaidAmount: string; unpaidCount: number }>(
      `/api/v1/expenses?${listQuery(f, page, size)}`)
    return { items: w.items.map(expense), total: w.total, totalAmount: new Decimal(w.totalAmount),
      unpaidAmount: new Decimal(w.unpaidAmount), unpaidCount: w.unpaidCount }
  },
  categories: async () => (await apiGet<{ categories: CategoryWire[] }>('/api/v1/expense-categories')).categories.map(category),
  record: async (i, key) => {
    const saved = await apiSend<ExpenseWire>('POST', '/api/v1/expenses', {
      expenseDate: i.date, categoryId: i.categoryId, amount: i.amount.trim(), payeeName: orNull(i.payee), paidNow: i.paidNow,
      moneyAccountId: i.paidNow ? i.accountId : null, mode: i.paidNow ? i.mode.toUpperCase() : null,
      reference: i.paidNow ? orNull(i.reference) : null,
      purchaseId: i.related?.kind === 'purchase' ? i.related.id : null, saleId: i.related?.kind === 'sale' ? i.related.id : null,
      godownId: i.godownId || null, description: orNull(i.description),
    }, { idempotencyKey: key })
    return saved.voucherNo
  },
  pay: async (id, i, key) => {
    await apiSend('POST', `/api/v1/expenses/${id}/pay`, {
      paymentDate: i.date, moneyAccountId: i.accountId, mode: i.mode.toUpperCase(), reference: orNull(i.reference),
    }, { idempotencyKey: key })
  },
  cancel: async (id, reason, key) => {
    await apiSend('POST', `/api/v1/expenses/${id}/cancel`, { reason }, { idempotencyKey: key })
  },
}

// ====================================================================== demo

const demoCategories: ExpenseCategory[] = EXPENSE_CATEGORIES.map((k) => ({ id: k, name_en: k, name_hi: null, systemKey: k, isActive: true }))
const notSaved = () => new ApiError(400, 'DEMO_NOT_SAVED', 'Not saved in the design preview.', [], null)

const demoRows: ExpenseRow[] = sampleExpenses.map((e) => ({
  id: e.id, voucherNo: e.expenseNo, date: e.date, category: demoCategories.find((c) => c.systemKey === e.category)!,
  amount: e.amount, payee: e.payee ?? '', description: e.description ?? '',
  payment: e.payment && {
    voucherNo: '', date: e.payment.date, mode: e.payment.mode, reference: e.payment.reference ?? '',
    account: sampleAccounts.find((a) => a.id === e.payment!.accountId) ?? null,
  },
  purchase: e.source?.kind === 'purchase' ? { id: e.source.id, number: e.source.ref } : null,
  sale: e.source?.kind === 'sale' ? { id: e.source.id, number: e.source.ref } : null,
  godown: null, fromBill: Boolean(e.source), cancelled: false, cancelReason: '',
}))

const sum = (rows: ExpenseRow[]) => rows.reduce((s, e) => s.plus(e.amount), new Decimal(0))

const demo: Source = {
  list: async (f, page, size) => {
    const q = f.q.trim().toLowerCase()
    const found = demoRows.filter((e) => (!f.from || e.date >= f.from) && (!f.to || e.date <= f.to)
      && (!f.category || e.category.id === f.category) && (!f.account || e.payment?.account?.id === f.account)
      && (!f.state || (f.state === 'paid' ? Boolean(e.payment) : f.state === 'unpaid' ? !e.payment : e.cancelled))
      && (!q || [e.payee, e.description, e.voucherNo, e.purchase?.number ?? '', e.sale?.number ?? ''].some((x) => x.toLowerCase().includes(q))))
    const unpaid = found.filter((e) => !e.payment && !e.cancelled)
    return { items: pageOf(found, page, size), total: found.length, totalAmount: sum(found.filter((e) => !e.cancelled)),
      unpaidAmount: sum(unpaid), unpaidCount: unpaid.length }
  },
  categories: async () => demoCategories,
  // Design preview: nothing is stored; the dialogs say so.
  record: async () => { throw notSaved() },
  pay: async () => { throw notSaved() },
  cancel: async () => { throw notSaved() },
}

const source: Source = USE_BACKEND ? backend : demo
