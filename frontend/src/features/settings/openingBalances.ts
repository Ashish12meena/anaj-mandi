import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { crops as sampleCrops, currentUser, firms as demoFirms, godowns as sampleGodowns, moneyAccounts as sampleAccounts, openingPartyBalances, openingStock } from '@/mocks/data'
import { allFarmers } from '@/mocks/farmerStore'
import { allClients } from '@/mocks/clientStore'
import { EXPENSE_CATEGORIES } from '@/mocks/money'
import { stockOf } from '@/mocks/stock'

/**
 * Opening balances (PRD 16), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/opening-balances; POST adds one; POST /{id}/cancel {reason}. Owner only for
 *   changes, and only while the go-live date is not locked (DATE_LOCKED). Each entry posts to the books
 *   on the server, so farmer and client balances and godown stock follow at once.
 * - Demo: the sample opening balances, changed in this browser tab only, with the same rules and error
 *   codes: VALIDATION_FAILED, OPENING_ALREADY_ENTERED, OPENING_ALREADY_CANCELLED, STOCK_NOT_ENOUGH.
 */

export type OpeningType = 'money_account' | 'farmer' | 'client' | 'stock' | 'unpaid_expense'

/** The sections of the Opening Balances screen and the entry type each one holds. */
export type OpeningSection = 'accounts' | 'farmers' | 'clients' | 'stock' | 'expenses'
export const SECTION_TYPE: Record<OpeningSection, OpeningType> = {
  accounts: 'money_account', farmers: 'farmer', clients: 'client', stock: 'stock', expenses: 'unpaid_expense',
}

export type OpeningEntry = {
  id: string
  type: OpeningType
  asOfDate: string
  /** Signed as entered: farmer + firm owes / − advance; client + owes the firm / − advance; money + balance.
   *  Stock: the value (quantity × cost). */
  amount: Decimal
  status: 'active' | 'cancelled'
  moneyAccount: { id: string; name: string } | null
  party: { id: string; name: string; village: string } | null
  godown: { id: string; name: string } | null
  crop: { id: string; name_en: string; name_hi: string | null } | null
  category: ExpenseCategoryOption | null
  quantityKg: string | null
  bagCount: number | null
  costPerKg: string | null
  payeeName: string
  notes: string
  createdAt: string
  cancelledAt: string | null
  cancelReason: string
  /** Stock no longer all in the godown: the entry cannot be cancelled. */
  stockShort: boolean
}

/** Seeded categories (with `key`) are translated from expenseCategory.<key>. */
export type ExpenseCategoryOption = { id: string; nameEn: string; nameHi: string | null; key: string | null }

export type OpeningBalances = {
  myRole: Role
  goLiveDate: string
  lockDate: string | null
  /** The go-live date is not locked: owners can still add and cancel. */
  open: boolean
  /** Active and cancelled, oldest first. */
  entries: OpeningEntry[]
  expenseCategories: (ExpenseCategoryOption & { isActive: boolean })[]
}

/** Form values as typed; only those of the type are sent. */
export type OpeningInput = {
  type: OpeningType
  moneyAccountId: string
  partyId: string
  godownId: string
  cropId: string
  expenseCategoryId: string
  /** Positive as typed; `advance` (farmer, client) or `overdrawn` (bank) makes it negative. */
  amount: string
  negative: boolean
  quantityKg: string
  bagCount: string
  costPerKg: string
  payeeName: string
  notes: string
}

export const emptyOpening = (type: OpeningType): OpeningInput => ({
  type, moneyAccountId: '', partyId: '', godownId: '', cropId: '', expenseCategoryId: '', amount: '', negative: false,
  quantityKg: '', bagCount: '', costPerKg: '', payeeName: '', notes: '',
})

const key = (firmId: string | undefined) => ['opening-balances', firmId] as const

export function useOpeningBalances(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => loadOpeningBalances(firmId!), enabled: firmId !== undefined })
}

/** The same read without React (tests, other modules). */
export const loadOpeningBalances = (firmId: string) => source.get(firmId)

/** Balances and stock come from the books, so the lists that show them refresh too. */
async function changed<T>(firmId: string, result: T): Promise<T> {
  await Promise.all(['opening-balances', 'farmers', 'clients', 'godowns', 'lock']
    .map((k) => queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  return result
}

export const openingBalancesApi = {
  async add(firmId: string, input: OpeningInput): Promise<OpeningEntry> {
    return changed(firmId, await source.add(firmId, input))
  },
  async cancel(firmId: string, id: string, reason: string): Promise<OpeningEntry> {
    return changed(firmId, await source.cancel(firmId, id, reason))
  },
}

/** Starting net position (PRD 16.3): money + stock + what clients owe − what the firm owes. */
export function openingSummary(entries: OpeningEntry[]) {
  const active = entries.filter((e) => e.status === 'active')
  const total = (type: OpeningType) => active.filter((e) => e.type === type).reduce((s, e) => s.plus(e.amount), new Decimal(0))
  const cash = total('money_account')
  const stock = total('stock')
  const clients = total('client')
  const farmers = total('farmer')
  const expenses = total('unpaid_expense')
  return { cash, stock, clients, farmers, expenses, net: cash.plus(stock).plus(clients).minus(farmers).minus(expenses) }
}

/** The value of a stock line as typed, or null while it is incomplete. */
export function stockValue(quantityKg: string, costPerKg: string): Decimal | null {
  try {
    const v = new Decimal(quantityKg.trim()).times(costPerKg.trim()).toDecimalPlaces(2, Decimal.ROUND_HALF_UP)
    return v.isFinite() && v.gt(0) ? v : null
  } catch {
    return null
  }
}

type Source = {
  get(firmId: string): Promise<OpeningBalances>
  add(firmId: string, input: OpeningInput): Promise<OpeningEntry>
  cancel(firmId: string, id: string, reason: string): Promise<OpeningEntry>
}

const signed = (i: OpeningInput) => (i.negative ? `-${i.amount.trim()}` : i.amount.trim())
const orNull = (value: string) => (value.trim() === '' ? null : value.trim())

// ====================================================================== backend

type EntryWire = {
  id: string; type: 'MONEY_ACCOUNT' | 'FARMER' | 'CLIENT' | 'STOCK' | 'UNPAID_EXPENSE'; asOfDate: string; amount: string
  status: 'ACTIVE' | 'CANCELLED'
  moneyAccount: { id: string; name: string } | null
  party: { id: string; name: string; villageCity: string | null } | null
  godown: { id: string; name: string } | null
  crop: { id: string; nameEn: string; nameHi: string | null } | null
  category: { id: string; nameEn: string; nameHi: string | null; key: string | null } | null
  quantityKg: string | null; bagCount: number | null; costPerKg: string | null; payeeName: string | null; notes: string | null
  createdAt: string; cancelledAt: string | null; cancelReason: string | null; stockShort: boolean
}

type BalancesWire = {
  myRole: 'OWNER' | 'STAFF'; goLiveDate: string; lockDate: string | null; open: boolean; entries: EntryWire[]
  expenseCategories: { id: string; nameEn: string; nameHi: string | null; key: string | null; isActive: boolean }[]
}

const lowerKey = (k: string | null) => (k ? k.toLowerCase() : null)

const fromWire = (w: EntryWire): OpeningEntry => ({
  id: w.id, type: w.type.toLowerCase() as OpeningType, asOfDate: w.asOfDate, amount: new Decimal(w.amount),
  status: w.status === 'ACTIVE' ? 'active' : 'cancelled', moneyAccount: w.moneyAccount,
  party: w.party && { id: w.party.id, name: w.party.name, village: w.party.villageCity ?? '' },
  godown: w.godown, crop: w.crop && { id: w.crop.id, name_en: w.crop.nameEn, name_hi: w.crop.nameHi },
  category: w.category && { ...w.category, key: lowerKey(w.category.key) },
  quantityKg: w.quantityKg, bagCount: w.bagCount, costPerKg: w.costPerKg, payeeName: w.payeeName ?? '',
  notes: w.notes ?? '', createdAt: w.createdAt, cancelledAt: w.cancelledAt, cancelReason: w.cancelReason ?? '',
  stockShort: w.stockShort,
})

const backend: Source = {
  get: async () => {
    const w = await apiGet<BalancesWire>('/api/v1/opening-balances')
    return {
      myRole: w.myRole === 'OWNER' ? 'owner' : 'staff', goLiveDate: w.goLiveDate, lockDate: w.lockDate, open: w.open,
      entries: w.entries.map(fromWire),
      expenseCategories: w.expenseCategories.map((c) => ({ ...c, key: lowerKey(c.key) })),
    }
  },
  add: async (_firmId, i) => {
    const t = i.type
    return fromWire(await apiSend<EntryWire>('POST', '/api/v1/opening-balances', {
      type: t.toUpperCase(),
      moneyAccountId: t === 'money_account' ? orNull(i.moneyAccountId) : null,
      partyId: t === 'farmer' || t === 'client' ? orNull(i.partyId) : null,
      godownId: t === 'stock' ? orNull(i.godownId) : null,
      cropId: t === 'stock' ? orNull(i.cropId) : null,
      expenseCategoryId: t === 'unpaid_expense' ? orNull(i.expenseCategoryId) : null,
      amount: t === 'stock' || !i.amount.trim() ? null : signed(i),
      quantityKg: t === 'stock' ? orNull(i.quantityKg) : null,
      bagCount: t === 'stock' ? orNull(i.bagCount) : null,
      costPerKg: t === 'stock' ? orNull(i.costPerKg) : null,
      payeeName: t === 'unpaid_expense' ? orNull(i.payeeName) : null,
      notes: orNull(i.notes),
    }))
  },
  cancel: async (_firmId, id, reason) =>
    fromWire(await apiSend<EntryWire>('POST', `/api/v1/opening-balances/${id}/cancel`, { reason: reason.trim() })),
}

// ====================================================================== demo

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const invalid = (field: string, code: string, message: string) =>
  new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', [{ field, code, message }], null)

const AMOUNT = /^\d+(\.\d{1,2})?$/
const QTY = /^\d+(\.\d{1,3})?$/
const COST = /^\d+(\.\d{1,4})?$/

const demoCategories = () => EXPENSE_CATEGORIES.map((k) => ({ id: k, nameEn: k, nameHi: null, key: k, isActive: true }))

function blank(firmId: string, type: OpeningType, amount: Decimal): OpeningEntry {
  const firm = demoFirms.find((f) => f.id === firmId) ?? demoFirms[0]
  return {
    id: `ob${Date.now()}${Math.floor(Math.random() * 1000)}`, type, asOfDate: firm.goLiveDate, amount, status: 'active',
    moneyAccount: null, party: null, godown: null, crop: null, category: null, quantityKg: null, bagCount: null,
    costPerKg: null, payeeName: '', notes: '', createdAt: `${firm.goLiveDate}T10:00:00+05:30`, cancelledAt: null,
    cancelReason: '', stockShort: false,
  }
}

const books = new Map<string, OpeningEntry[]>()

/** The sample opening balances belong to the first sample firm. */
function book(firmId: string): OpeningEntry[] {
  let entries = books.get(firmId)
  if (!entries) {
    entries = []
    if (firmId === demoFirms[0].id) {
      for (const a of sampleAccounts.filter((s) => !new Decimal(s.openingBalance).isZero())) {
        entries.push({ ...blank(firmId, 'money_account', new Decimal(a.openingBalance)), id: `oba-${a.id}`, moneyAccount: { id: a.id, name: a.name } })
      }
      for (const o of openingPartyBalances) {
        const p = (o.kind === 'farmer' ? allFarmers() : allClients()).find((x) => x.id === o.partyId)
        entries.push({
          ...blank(firmId, o.kind, new Decimal(o.amount)), id: o.id, notes: o.note,
          party: p ? { id: p.id, name: p.name, village: p.village } : null,
        })
      }
      for (const s of openingStock) {
        const g = sampleGodowns.find((x) => x.id === s.godownId)
        const c = sampleCrops.find((x) => x.id === s.cropId)
        entries.push({
          ...blank(firmId, 'stock', new Decimal(s.kg).times(s.costPerKg).toDecimalPlaces(2)), id: s.id,
          godown: g ? { id: g.id, name: g.name_en } : null, crop: c ? { id: c.id, name_en: c.name_en, name_hi: c.name_hi ?? null } : null,
          quantityKg: s.kg, costPerKg: s.costPerKg,
        })
      }
    }
    books.set(firmId, entries)
  }
  return entries.map((e) => (e.type === 'stock' && e.status === 'active' && e.godown && e.crop
    ? { ...e, stockShort: stockOf(e.godown.id, e.crop.id).availableKg.lt(e.quantityKg ?? 0) }
    : e))
}

function demoOpen(firmId: string) {
  const firm = demoFirms.find((f) => f.id === firmId) ?? demoFirms[0]
  return { firm, open: !(firm.lockDate && firm.lockDate >= firm.goLiveDate) }
}

function demoCheck(firmId: string) {
  if (currentUser.role !== 'owner') throw refuse(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.')
  if (!demoOpen(firmId).open) throw refuse(409, 'DATE_LOCKED', 'The books are locked up to the lock date.')
}

function demoAmount(i: OpeningInput, positiveOnly: boolean): Decimal {
  const typed = i.amount.trim()
  if (!typed) throw invalid('amount', 'REQUIRED', 'This is required.')
  if (!AMOUNT.test(typed)) throw invalid('amount', 'INVALID_FORMAT', 'Enter rupees and paise (at most 2 decimals).')
  const value = new Decimal(typed)
  if (value.isZero()) throw invalid('amount', 'OUT_OF_RANGE', 'Enter an amount other than zero.')
  return i.negative && !positiveOnly ? value.neg() : value
}

/** Every missing or badly formed field at once, like the server, before any lookup. */
function demoFields(i: OpeningInput) {
  const errors: { field: string; code: string; message: string }[] = []
  const check = (rule: () => unknown) => {
    try { rule() } catch (e) { if (e instanceof ApiError) errors.push(...e.errors); else throw e }
  }
  const required = (value: string, field: string) => { if (!value) throw invalid(field, 'REQUIRED', 'This is required.') }
  if (i.type === 'money_account') check(() => required(i.moneyAccountId, 'moneyAccountId'))
  if (i.type === 'farmer' || i.type === 'client') check(() => required(i.partyId, 'partyId'))
  if (i.type === 'unpaid_expense') check(() => required(i.expenseCategoryId, 'expenseCategoryId'))
  if (i.type !== 'stock') check(() => demoAmount(i, i.type === 'unpaid_expense'))
  if (i.type === 'stock') {
    check(() => required(i.godownId, 'godownId'))
    check(() => required(i.cropId, 'cropId'))
    if (!QTY.test(i.quantityKg.trim()) || new Decimal(i.quantityKg.trim()).lte(0)) errors.push({ field: 'quantityKg', code: 'OUT_OF_RANGE', message: 'Enter a quantity above zero.' })
    if (!COST.test(i.costPerKg.trim()) || new Decimal(i.costPerKg.trim()).lte(0)) errors.push({ field: 'costPerKg', code: 'OUT_OF_RANGE', message: 'Enter a cost per kg above zero.' })
    if (i.bagCount.trim() && !/^\d+$/.test(i.bagCount.trim())) errors.push({ field: 'bagCount', code: 'OUT_OF_RANGE', message: 'Bags cannot be less than zero.' })
  }
  if (errors.length) throw new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', errors, null)
}

const demo: Source = {
  get: async (firmId) => {
    const { firm, open } = demoOpen(firmId)
    return { myRole: currentUser.role, goLiveDate: firm.goLiveDate, lockDate: firm.lockDate, open, entries: book(firmId), expenseCategories: demoCategories() }
  },
  add: async (firmId, i) => {
    demoCheck(firmId)
    demoFields(i)
    const entries = book(firmId)
    const active = entries.filter((e) => e.status === 'active')
    let entry: OpeningEntry
    if (i.type === 'money_account') {
      if (!i.moneyAccountId) throw invalid('moneyAccountId', 'REQUIRED', 'This is required.')
      const a = sampleAccounts.find((x) => x.id === i.moneyAccountId)
      if (!a) throw refuse(404, 'MONEY_ACCOUNT_NOT_FOUND', 'Cash or bank account not found.')
      const amount = demoAmount(i, false)
      if (active.some((e) => e.moneyAccount?.id === a.id)) throw refuse(409, 'OPENING_ALREADY_ENTERED', 'Already entered.')
      entry = { ...blank(firmId, i.type, amount), moneyAccount: { id: a.id, name: a.name } }
    } else if (i.type === 'farmer' || i.type === 'client') {
      if (!i.partyId) throw invalid('partyId', 'REQUIRED', 'This is required.')
      const p = (i.type === 'farmer' ? allFarmers() : allClients()).find((x) => x.id === i.partyId)
      if (!p) throw refuse(404, 'PARTY_NOT_FOUND', 'Not found.')
      entry = { ...blank(firmId, i.type, demoAmount(i, false)), party: { id: p.id, name: p.name, village: p.village } }
    } else if (i.type === 'stock') {
      if (!i.godownId) throw invalid('godownId', 'REQUIRED', 'This is required.')
      if (!i.cropId) throw invalid('cropId', 'REQUIRED', 'This is required.')
      if (!QTY.test(i.quantityKg.trim()) || new Decimal(i.quantityKg.trim()).lte(0)) throw invalid('quantityKg', 'OUT_OF_RANGE', 'Enter a quantity above zero.')
      if (!COST.test(i.costPerKg.trim()) || new Decimal(i.costPerKg.trim()).lte(0)) throw invalid('costPerKg', 'OUT_OF_RANGE', 'Enter a cost per kg above zero.')
      if (i.bagCount.trim() && !/^\d+$/.test(i.bagCount.trim())) throw invalid('bagCount', 'OUT_OF_RANGE', 'Bags cannot be less than zero.')
      const value = stockValue(i.quantityKg, i.costPerKg)
      if (!value) throw invalid('costPerKg', 'OUT_OF_RANGE', 'The stock value must be more than zero.')
      if (active.some((e) => e.godown?.id === i.godownId && e.crop?.id === i.cropId)) throw refuse(409, 'OPENING_ALREADY_ENTERED', 'Already entered.')
      const g = sampleGodowns.find((x) => x.id === i.godownId)
      const c = sampleCrops.find((x) => x.id === i.cropId)
      entry = {
        ...blank(firmId, 'stock', value), godown: { id: i.godownId, name: g?.name_en ?? i.godownId },
        crop: { id: i.cropId, name_en: c?.name_en ?? i.cropId, name_hi: c?.name_hi ?? null },
        quantityKg: i.quantityKg.trim(), costPerKg: i.costPerKg.trim(), bagCount: i.bagCount.trim() ? Number(i.bagCount) : null,
      }
    } else {
      if (!i.expenseCategoryId) throw invalid('expenseCategoryId', 'REQUIRED', 'This is required.')
      const category = demoCategories().find((c) => c.id === i.expenseCategoryId)
      if (!category) throw refuse(404, 'EXPENSE_CATEGORY_NOT_FOUND', 'Expense category not found.')
      entry = { ...blank(firmId, 'unpaid_expense', demoAmount(i, true)), category, payeeName: i.payeeName.trim() }
    }
    entry = { ...entry, notes: i.notes.trim().replace(/\s+/g, ' ') }
    books.set(firmId, [...(books.get(firmId) ?? []), entry])
    return entry
  },
  cancel: async (firmId, id, reason) => {
    demoCheck(firmId)
    const entry = book(firmId).find((e) => e.id === id)
    if (!entry) throw refuse(404, 'OPENING_NOT_FOUND', 'Opening balance not found.')
    if (entry.status !== 'active') throw refuse(409, 'OPENING_ALREADY_CANCELLED', 'This opening balance is already cancelled.')
    const why = reason.trim().replace(/\s+/g, ' ')
    if (!why) throw invalid('reason', 'REQUIRED', 'Give a reason for cancelling.')
    if (entry.stockShort) throw refuse(409, 'STOCK_NOT_ENOUGH', 'Not enough stock in this godown.')
    const cancelled: OpeningEntry = { ...entry, status: 'cancelled', cancelledAt: new Date().toISOString(), cancelReason: why, stockShort: false }
    books.set(firmId, (books.get(firmId) ?? []).map((e) => (e.id === id ? cancelled : e)))
    return cancelled
  },
}

const source: Source = USE_BACKEND ? backend : demo
