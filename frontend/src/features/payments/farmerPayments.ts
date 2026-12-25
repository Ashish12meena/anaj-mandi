import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { firms, moneyAccounts as sampleAccounts, openingPartyBalances } from '@/mocks/data'
import { farmerLedger, farmerPayments as samplePayments, purchases as samplePurchases } from '@/mocks/transactions'
import { allFarmers } from '@/mocks/farmerStore'

/**
 * Payments to farmers (PRD 12.2-12.3), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/farmer-payments (register, open bills, record, cancel) and
 *   /api/v1/farmers/{id}/statement (the farmer's ledger). The server numbers the voucher, posts the
 *   books and applies the payment to the bills; whatever is not applied is an advance.
 * - Demo: the sample payments and purchases; recording and cancelling are not stored.
 */

export type BillKind = 'purchase' | 'opening'
export type PartyRef = { id: string; name: string; village: string }

/** A bill still owed to a farmer: a confirmed purchase, or what the paper books said on the go-live date. */
export type FarmerBill = {
  id: string
  kind: BillKind
  /** Bill number; '' for an opening balance. */
  ref: string
  /** Boli Parchi No.; '' when none. */
  parchi: string
  date: string
  amount: Decimal
  paid: Decimal
  outstanding: Decimal
  farmer: PartyRef
}

export type FarmerPaymentRecord = {
  id: string
  voucherNo: string
  date: string
  farmer: PartyRef
  amount: Decimal
  account: { id: string; name: string } | null
  mode: string
  reference: string
  notes: string
  cancelled: boolean
  cancelReason: string | null
  /** What its active allocations settle; the rest is an advance. */
  applied: Decimal
  advance: Decimal
  allocations: { billId: string; kind: BillKind; ref: string; date: string; amount: Decimal; released: boolean }[]
}

export type FarmerPaymentFilters = { from: string; to: string; q: string; account: string; mode: string; farmer?: string; status?: string }
export type FarmerPaymentPage = { items: FarmerPaymentRecord[]; total: number; page: number; size: number; totalAmount: Decimal }

export type FarmerPaymentInput = {
  farmerId: string; date: string; amount: string; accountId: string; mode: string; reference: string; notes: string
  /** null: the server settles the oldest dues first. */
  allocations: { billId: string; amount: string }[] | null
}

export type StatementSource = 'purchase' | 'payment' | 'opening' | 'deduction'
export type FarmerStatementEntry = { date: string; source: StatementSource; cancelled: boolean; ref: string; parchi: string; sourceId: string | null; change: Decimal }
export type FarmerStatement = { balance: Decimal; entries: FarmerStatementEntry[] }

export const PAYMENTS_PAGE_SIZE = 50

const keys = {
  all: (firmId: string | undefined) => ['farmer-payments', firmId] as const,
  list: (firmId: string | undefined, f: FarmerPaymentFilters, page: number) => ['farmer-payments', firmId, 'list', f, page] as const,
  bills: (firmId: string | undefined, farmerId: string | undefined) => ['farmer-payments', firmId, 'bills', farmerId ?? 'all'] as const,
  statement: (firmId: string | undefined, farmerId: string) => ['farmer-payments', firmId, 'statement', farmerId] as const,
}

export function useFarmerPayments(firmId: string | undefined, filters: FarmerPaymentFilters, page: number, size = PAYMENTS_PAGE_SIZE) {
  return useQuery({
    queryKey: [...keys.list(firmId, filters, page), size],
    queryFn: () => source.list(filters, page, size),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

/** Open bills of one farmer, or of every farmer (farmerId undefined), oldest first. */
export function useFarmerOpenBills(firmId: string | undefined, farmerId?: string, enabled = true) {
  return useQuery({
    queryKey: keys.bills(firmId, farmerId),
    queryFn: () => source.openBills(farmerId),
    enabled: firmId !== undefined && enabled,
  })
}

export function useFarmerStatement(firmId: string | undefined, farmerId: string) {
  return useQuery({ queryKey: keys.statement(firmId, farmerId), queryFn: () => source.statement(farmerId), enabled: firmId !== undefined })
}

/** After a payment is recorded or cancelled: balances, bills, purchases and money all move. */
async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all(['farmer-payments', 'farmers', 'purchases', 'money-accounts'].map((k) =>
    queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  await queryClient.invalidateQueries({ queryKey: ['money-accounts'] })
  return value
}

/** Every payment that matches, for a file. */
export const loadAllFarmerPayments = async (filters: FarmerPaymentFilters) => (await source.list(filters, 'all', 0)).items

export const farmerPaymentsApi = {
  /** Takes an idempotency key (`newActionKey()`), made once per user action and sent again on a retry. */
  record: (firmId: string, input: FarmerPaymentInput, key: string) => changed(firmId, source.record(input, key)),
  /** Owner only, with a reason: the farmer is owed it again and the money is back in the account. */
  cancel: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancel(id, reason, key)),
}

type Source = {
  list(f: FarmerPaymentFilters, page: PageNo, size: number): Promise<FarmerPaymentPage>
  openBills(farmerId?: string): Promise<FarmerBill[]>
  statement(farmerId: string): Promise<FarmerStatement>
  record(input: FarmerPaymentInput, key: string): Promise<FarmerPaymentRecord>
  cancel(id: string, reason: string, key: string): Promise<FarmerPaymentRecord>
}

const ZERO = new Decimal(0)
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

type PartyWire = { id: string; name: string; village: string | null }
type PaymentWire = {
  id: string; voucherNo: string; paymentDate: string; farmer: PartyWire | null; amount: string
  account: { id: string; name: string; type: string } | null; mode: string; reference: string | null; notes: string | null
  status: string; applied: string; advance: string
  allocations: { billId: string; billKind: string; billRef: string | null; billDate: string; amount: string; status: string }[]
  cancelReason: string | null
}
type BillWire = { id: string; kind: string; ref: string | null; lotRef: string | null; date: string; amount: string; paid: string; outstanding: string; farmer: PartyWire }
type StatementWire = { balance: string; entries: { date: string; source: string; cancelled: boolean; ref: string | null; lotRef: string | null; sourceId: string | null; change: string }[] }

const party = (w: PartyWire | null): PartyRef => ({ id: w?.id ?? '', name: w?.name ?? '', village: w?.village ?? '' })
const kind = (w: string): BillKind => (w === 'OPENING_BALANCE' ? 'opening' : 'purchase')

const paymentFromWire = (w: PaymentWire): FarmerPaymentRecord => ({
  id: w.id, voucherNo: w.voucherNo, date: w.paymentDate, farmer: party(w.farmer), amount: new Decimal(w.amount),
  account: w.account && { id: w.account.id, name: w.account.name }, mode: w.mode.toLowerCase(), reference: w.reference ?? '',
  notes: w.notes ?? '', cancelled: w.status === 'CANCELLED', cancelReason: w.cancelReason,
  applied: new Decimal(w.applied), advance: new Decimal(w.advance),
  allocations: w.allocations.map((a) => ({ billId: a.billId, kind: kind(a.billKind), ref: a.billRef ?? '', date: a.billDate,
    amount: new Decimal(a.amount), released: a.status === 'RELEASED' })),
})

const billFromWire = (w: BillWire): FarmerBill => ({
  id: w.id, kind: kind(w.kind), ref: w.ref ?? '', parchi: w.lotRef ?? '', date: w.date, amount: new Decimal(w.amount), paid: new Decimal(w.paid),
  outstanding: new Decimal(w.outstanding), farmer: party(w.farmer),
})

const SOURCES: Record<string, StatementSource> = {
  PURCHASE: 'purchase', PAYMENT: 'payment', OPENING_BALANCE_ENTRY: 'opening', FARMER_ADJUSTMENT_REQUEST: 'deduction',
}

const listQuery = (f: FarmerPaymentFilters, page: PageNo, size: number) => {
  const p = pageParams(page, size)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.q.trim()) p.set('q', f.q.trim())
  if (f.account) p.set('accountId', f.account)
  if (f.mode) p.set('mode', f.mode.toUpperCase())
  if (f.farmer) p.set('farmerId', f.farmer)
  if (f.status) p.set('status', f.status.toUpperCase())
  return p.toString()
}

const backend: Source = {
  list: async (f, page, size) => {
    const w = await apiGet<{ items: PaymentWire[]; total: number; page: number; size: number; totalAmount: string }>(
      `/api/v1/farmer-payments?${listQuery(f, page, size)}`)
    return { items: w.items.map(paymentFromWire), total: w.total, page: w.page, size: w.size, totalAmount: new Decimal(w.totalAmount) }
  },
  openBills: async (farmerId) => (await apiGet<{ bills: BillWire[] }>(
    `/api/v1/farmer-payments/open-bills${farmerId ? `?farmerId=${farmerId}` : ''}`)).bills.map(billFromWire),
  statement: async (farmerId) => {
    const w = await apiGet<StatementWire>(`/api/v1/farmers/${farmerId}/statement`)
    return {
      balance: new Decimal(w.balance),
      entries: w.entries.map((e) => ({ date: e.date, source: SOURCES[e.source] ?? 'deduction', cancelled: e.cancelled, ref: e.ref ?? '',
        parchi: e.lotRef ?? '', sourceId: e.sourceId, change: new Decimal(e.change) })),
    }
  },
  record: async (i, key) => paymentFromWire(await apiSend<PaymentWire>('POST', '/api/v1/farmer-payments', {
    farmerId: i.farmerId, paymentDate: i.date, amount: i.amount.trim(), moneyAccountId: i.accountId, mode: i.mode.toUpperCase(),
    reference: orNull(i.reference), notes: orNull(i.notes),
    allocations: i.allocations && i.allocations.map((a) => ({ billId: a.billId, amount: a.amount.trim() })),
  }, { idempotencyKey: key })),
  cancel: async (id, reason, key) => paymentFromWire(await apiSend<PaymentWire>('POST', `/api/v1/farmer-payments/${id}/cancel`,
    { reason }, { idempotencyKey: key })),
}

// ====================================================================== demo

const farmerRef = (id: string): PartyRef => {
  const f = allFarmers().find((x) => x.id === id)
  return { id, name: f?.name ?? '', village: f?.village ?? '' }
}

const demoBills = (farmerId?: string): FarmerBill[] => [
  ...openingPartyBalances.filter((o) => o.kind === 'farmer' && (!farmerId || o.partyId === farmerId) && Number(o.amount) > 0)
    .map((o) => ({ id: o.id, kind: 'opening' as const, ref: '', parchi: '', date: firms[0].goLiveDate, amount: new Decimal(o.amount), paid: ZERO,
      outstanding: new Decimal(o.amount), farmer: farmerRef(o.partyId) })),
  ...samplePurchases.filter((p) => (!farmerId || p.farmerId === farmerId) && p.status === 'confirmed' && p.outstanding.gt(0))
    .map((p) => ({ id: p.id, kind: 'purchase' as const, ref: p.billNo!, parchi: p.details?.lotRef ?? '', date: p.date, amount: p.netPayable, paid: p.paidAmount,
      outstanding: p.outstanding, farmer: farmerRef(p.farmerId) })),
].sort((a, b) => Number(a.kind !== 'opening') - Number(b.kind !== 'opening') || a.date.localeCompare(b.date))

const demoPayment = (p: (typeof samplePayments)[number]): FarmerPaymentRecord => {
  const applied = p.allocations.reduce((s, a) => s.plus(a.amount), ZERO)
  return {
    id: p.id, voucherNo: p.voucherNo, date: p.date, farmer: farmerRef(p.farmerId), amount: p.amount,
    account: { id: p.accountId, name: sampleAccounts.find((a) => a.id === p.accountId)?.name ?? '' }, mode: p.mode,
    reference: p.reference ?? '', notes: '', cancelled: false, cancelReason: null, applied, advance: p.amount.minus(applied),
    allocations: p.allocations.map((a) => {
      const bill = samplePurchases.find((x) => x.id === a.purchaseId)
      return { billId: a.purchaseId, kind: 'purchase' as const, ref: bill?.billNo ?? '', date: bill?.date ?? p.date, amount: a.amount, released: false }
    }),
  }
}

const notSaved = () => new ApiError(400, 'DEMO_NOT_SAVED', 'Not saved in the design preview.', [], null)

const demo: Source = {
  list: async (f, page, size) => {
    const q = f.q.trim().toLowerCase()
    const found = samplePayments.map(demoPayment)
      .filter((r) => (!f.from || r.date >= f.from) && (!f.to || r.date <= f.to) && (!f.account || r.account?.id === f.account)
        && (!f.mode || r.mode === f.mode) && (!f.farmer || r.farmer.id === f.farmer)
        && (!q || r.farmer.name.toLowerCase().includes(q) || r.voucherNo.toLowerCase().includes(q)))
      .sort((a, b) => b.date.localeCompare(a.date) || b.voucherNo.localeCompare(a.voucherNo))
    return { items: pageOf(found, page, size), total: found.length, page: page === 'all' ? 1 : page, size,
      totalAmount: found.reduce((s, r) => s.plus(r.amount), ZERO) }
  },
  openBills: async (farmerId) => demoBills(farmerId),
  statement: async (farmerId) => {
    const entries = farmerLedger(farmerId).map((e) => ({ date: e.date, source: e.kind, cancelled: false, ref: e.ref,
      parchi: (e.kind === 'purchase' && samplePurchases.find((p) => p.id === e.linkId)?.details?.lotRef) || '',
      sourceId: e.linkId ?? null, change: e.change }))
    return { balance: entries.reduce((s, e) => s.plus(e.change), ZERO), entries }
  },
  // Design preview: nothing is stored; the screen says so.
  record: async () => { throw notSaved() },
  cancel: async () => { throw notSaved() },
}

/** Demo open bills, without waiting: the sample screens that still read them synchronously. */
export const sampleFarmerBills = demoBills

const source: Source = USE_BACKEND ? backend : demo
