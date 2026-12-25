import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { firms, moneyAccounts as sampleAccounts, openingPartyBalances } from '@/mocks/data'
import { clientLedger, clientReceipts as sampleReceipts, sales as sampleSales } from '@/mocks/stock'
import { allClients } from '@/mocks/clientStore'

/**
 * Receipts from clients and mills (PRD 14.6, 20.3), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/client-receipts (register, open bills, record, cancel) and
 *   /api/v1/clients/{id}/statement (the client's ledger). The server numbers the voucher, posts the
 *   books and applies the receipt to the bills, oldest first unless the bills are chosen; whatever is
 *   not applied is an advance, which the client's next sale takes.
 * - Demo: the sample receipts and sales; recording and cancelling are not stored.
 */

export type ClientBillKind = 'sale' | 'opening'
export type ClientRef = { id: string; name: string; village: string }

/** A bill the client still owes: a confirmed sale, or what the paper books said on the go-live date. */
export type ClientBill = {
  id: string
  kind: ClientBillKind
  /** Sale number; '' for an opening balance. */
  ref: string
  date: string
  amount: Decimal
  paid: Decimal
  outstanding: Decimal
  client: ClientRef
}

export type ClientReceiptRecord = {
  id: string
  voucherNo: string
  date: string
  client: ClientRef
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
  allocations: { billId: string; kind: ClientBillKind; ref: string; date: string; amount: Decimal; released: boolean }[]
}

export type ClientReceiptFilters = { from: string; to: string; q: string; account: string; mode: string; client?: string; status?: string }
export type ClientReceiptPage = { items: ClientReceiptRecord[]; total: number; page: number; size: number; totalAmount: Decimal }

export type ClientReceiptInput = {
  clientId: string; date: string; amount: string; accountId: string; mode: string; reference: string; notes: string
  /** null: the server settles the oldest dues first. */
  allocations: { billId: string; amount: string }[] | null
}

export type ClientStatementSource = 'sale' | 'receipt' | 'opening'
export type ClientStatementEntry = { date: string; source: ClientStatementSource; cancelled: boolean; ref: string; sourceId: string | null; change: Decimal }
export type ClientStatement = { balance: Decimal; entries: ClientStatementEntry[] }

export const RECEIPTS_PAGE_SIZE = 50

const keys = {
  list: (firmId: string | undefined, f: ClientReceiptFilters, page: number) => ['client-receipts', firmId, 'list', f, page] as const,
  bills: (firmId: string | undefined, clientId: string | undefined) => ['client-receipts', firmId, 'bills', clientId ?? 'all'] as const,
  statement: (firmId: string | undefined, clientId: string) => ['client-receipts', firmId, 'statement', clientId] as const,
}

export function useClientReceipts(firmId: string | undefined, filters: ClientReceiptFilters, page: number, size = RECEIPTS_PAGE_SIZE) {
  return useQuery({
    queryKey: [...keys.list(firmId, filters, page), size],
    queryFn: () => source.list(filters, page, size),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

/** Open bills of one client, or of every client (clientId undefined), oldest first. */
export function useClientOpenBills(firmId: string | undefined, clientId?: string, enabled = true) {
  return useQuery({
    queryKey: keys.bills(firmId, clientId),
    queryFn: () => source.openBills(clientId),
    enabled: firmId !== undefined && enabled,
  })
}

export function useClientStatement(firmId: string | undefined, clientId: string) {
  return useQuery({ queryKey: keys.statement(firmId, clientId), queryFn: () => source.statement(clientId), enabled: firmId !== undefined })
}

/** After a receipt is recorded or cancelled: balances, bills, sales and money all move. */
async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all(['client-receipts', 'clients', 'sales', 'money-accounts'].map((k) =>
    queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  await queryClient.invalidateQueries({ queryKey: ['money-accounts'] })
  return value
}

/** Every receipt that matches, for a file. */
export const loadAllClientReceipts = async (filters: ClientReceiptFilters) => (await source.list(filters, 'all', 0)).items

export const clientReceiptsApi = {
  /** Takes an idempotency key (`newActionKey()`), made once per user action and sent again on a retry. */
  record: (firmId: string, input: ClientReceiptInput, key: string) => changed(firmId, source.record(input, key)),
  /** Owner only, with a reason: the client owes it again and the money leaves the account. */
  cancel: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancel(id, reason, key)),
}

type Source = {
  list(f: ClientReceiptFilters, page: PageNo, size: number): Promise<ClientReceiptPage>
  openBills(clientId?: string): Promise<ClientBill[]>
  statement(clientId: string): Promise<ClientStatement>
  record(input: ClientReceiptInput, key: string): Promise<ClientReceiptRecord>
  cancel(id: string, reason: string, key: string): Promise<ClientReceiptRecord>
}

const ZERO = new Decimal(0)
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

type PartyWire = { id: string; name: string; village: string | null }
type ReceiptWire = {
  id: string; voucherNo: string; receiptDate: string; client: PartyWire | null; amount: string
  account: { id: string; name: string; type: string } | null; mode: string; reference: string | null; notes: string | null
  status: string; applied: string; advance: string
  allocations: { billId: string; billKind: string; billRef: string | null; billDate: string; amount: string; status: string }[]
  cancelReason: string | null
}
type BillWire = { id: string; kind: string; ref: string | null; date: string; amount: string; paid: string; outstanding: string; client: PartyWire }
type StatementWire = { balance: string; entries: { date: string; source: string; cancelled: boolean; ref: string | null; sourceId: string | null; change: string }[] }

const party = (w: PartyWire | null): ClientRef => ({ id: w?.id ?? '', name: w?.name ?? '', village: w?.village ?? '' })
const kind = (w: string): ClientBillKind => (w === 'OPENING_BALANCE' ? 'opening' : 'sale')

const receiptFromWire = (w: ReceiptWire): ClientReceiptRecord => ({
  id: w.id, voucherNo: w.voucherNo, date: w.receiptDate, client: party(w.client), amount: new Decimal(w.amount),
  account: w.account && { id: w.account.id, name: w.account.name }, mode: w.mode.toLowerCase(), reference: w.reference ?? '',
  notes: w.notes ?? '', cancelled: w.status === 'CANCELLED', cancelReason: w.cancelReason,
  applied: new Decimal(w.applied), advance: new Decimal(w.advance),
  allocations: w.allocations.map((a) => ({ billId: a.billId, kind: kind(a.billKind), ref: a.billRef ?? '', date: a.billDate,
    amount: new Decimal(a.amount), released: a.status === 'RELEASED' })),
})

const billFromWire = (w: BillWire): ClientBill => ({
  id: w.id, kind: kind(w.kind), ref: w.ref ?? '', date: w.date, amount: new Decimal(w.amount), paid: new Decimal(w.paid),
  outstanding: new Decimal(w.outstanding), client: party(w.client),
})

const SOURCES: Record<string, ClientStatementSource> = { SALE: 'sale', PAYMENT: 'receipt', OPENING_BALANCE_ENTRY: 'opening' }

const listQuery = (f: ClientReceiptFilters, page: PageNo, size: number) => {
  const p = pageParams(page, size)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.q.trim()) p.set('q', f.q.trim())
  if (f.account) p.set('accountId', f.account)
  if (f.mode) p.set('mode', f.mode.toUpperCase())
  if (f.client) p.set('clientId', f.client)
  if (f.status) p.set('status', f.status.toUpperCase())
  return p.toString()
}

const backend: Source = {
  list: async (f, page, size) => {
    const w = await apiGet<{ items: ReceiptWire[]; total: number; page: number; size: number; totalAmount: string }>(
      `/api/v1/client-receipts?${listQuery(f, page, size)}`)
    return { items: w.items.map(receiptFromWire), total: w.total, page: w.page, size: w.size, totalAmount: new Decimal(w.totalAmount) }
  },
  openBills: async (clientId) => (await apiGet<{ bills: BillWire[] }>(
    `/api/v1/client-receipts/open-bills${clientId ? `?clientId=${clientId}` : ''}`)).bills.map(billFromWire),
  statement: async (clientId) => {
    const w = await apiGet<StatementWire>(`/api/v1/clients/${clientId}/statement`)
    return {
      balance: new Decimal(w.balance),
      entries: w.entries.map((e) => ({ date: e.date, source: SOURCES[e.source] ?? 'receipt', cancelled: e.cancelled, ref: e.ref ?? '',
        sourceId: e.sourceId, change: new Decimal(e.change) })),
    }
  },
  record: async (i, key) => receiptFromWire(await apiSend<ReceiptWire>('POST', '/api/v1/client-receipts', {
    clientId: i.clientId, receiptDate: i.date, amount: i.amount.trim(), moneyAccountId: i.accountId, mode: i.mode.toUpperCase(),
    reference: orNull(i.reference), notes: orNull(i.notes),
    allocations: i.allocations && i.allocations.map((a) => ({ billId: a.billId, amount: a.amount.trim() })),
  }, { idempotencyKey: key })),
  cancel: async (id, reason, key) => receiptFromWire(await apiSend<ReceiptWire>('POST', `/api/v1/client-receipts/${id}/cancel`,
    { reason }, { idempotencyKey: key })),
}

// ====================================================================== demo

const clientRef = (id: string): ClientRef => {
  const c = allClients().find((x) => x.id === id)
  return { id, name: c?.name ?? '', village: c?.village ?? '' }
}

const demoBills = (clientId?: string): ClientBill[] => [
  ...openingPartyBalances.filter((o) => o.kind === 'client' && (!clientId || o.partyId === clientId) && Number(o.amount) > 0)
    .map((o) => ({ id: o.id, kind: 'opening' as const, ref: '', date: firms[0].goLiveDate, amount: new Decimal(o.amount), paid: ZERO,
      outstanding: new Decimal(o.amount), client: clientRef(o.partyId) })),
  ...sampleSales.filter((s) => (!clientId || s.clientId === clientId) && s.status === 'confirmed' && s.outstanding.gt(0))
    .map((s) => ({ id: s.id, kind: 'sale' as const, ref: s.saleNo!, date: s.date, amount: s.netReceivable, paid: s.receivedAmount,
      outstanding: s.outstanding, client: clientRef(s.clientId) })),
].sort((a, b) => Number(a.kind !== 'opening') - Number(b.kind !== 'opening') || a.date.localeCompare(b.date))

const demoReceipt = (r: (typeof sampleReceipts)[number]): ClientReceiptRecord => {
  const applied = r.allocations.reduce((s, a) => s.plus(a.amount), ZERO)
  return {
    id: r.id, voucherNo: r.voucherNo, date: r.date, client: clientRef(r.clientId), amount: r.amount,
    account: { id: r.accountId, name: sampleAccounts.find((a) => a.id === r.accountId)?.name ?? '' }, mode: r.mode,
    reference: r.reference ?? '', notes: '', cancelled: false, cancelReason: null, applied, advance: r.amount.minus(applied),
    allocations: r.allocations.map((a) => {
      const bill = sampleSales.find((x) => x.id === a.saleId)
      return { billId: a.saleId, kind: 'sale' as const, ref: bill?.saleNo ?? '', date: bill?.date ?? r.date, amount: a.amount, released: false }
    }),
  }
}

const notSaved = () => new ApiError(400, 'DEMO_NOT_SAVED', 'Not saved in the design preview.', [], null)

const demo: Source = {
  list: async (f, page, size) => {
    const q = f.q.trim().toLowerCase()
    const found = sampleReceipts.map(demoReceipt)
      .filter((r) => (!f.from || r.date >= f.from) && (!f.to || r.date <= f.to) && (!f.account || r.account?.id === f.account)
        && (!f.mode || r.mode === f.mode) && (!f.client || r.client.id === f.client)
        && (!q || r.client.name.toLowerCase().includes(q) || r.voucherNo.toLowerCase().includes(q)))
      .sort((a, b) => b.date.localeCompare(a.date) || b.voucherNo.localeCompare(a.voucherNo))
    return { items: pageOf(found, page, size), total: found.length, page: page === 'all' ? 1 : page, size,
      totalAmount: found.reduce((s, r) => s.plus(r.amount), ZERO) }
  },
  openBills: async (clientId) => demoBills(clientId),
  statement: async (clientId) => {
    const entries = clientLedger(clientId).map((e) => ({ date: e.date, source: e.kind, cancelled: false, ref: e.ref,
      sourceId: e.linkId ?? null, change: e.change }))
    return { balance: entries.reduce((s, e) => s.plus(e.change), ZERO), entries }
  },
  // Design preview: nothing is stored; the screen says so.
  record: async () => { throw notSaved() },
  cancel: async () => { throw notSaved() },
}

const source: Source = USE_BACKEND ? backend : demo
