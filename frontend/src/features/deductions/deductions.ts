import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { farmers as sampleFarmers } from '@/mocks/data'
import { deductionRequests, purchases as samplePurchases } from '@/mocks/transactions'

/**
 * Additional farmer deductions with the owner's approval (PRD 12.4-12.6), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/farmer-deductions (the register, paged, with the firm's pending count),
 *   POST /api/v1/farmer-deductions (any member asks), and the owner's POST .../{id}/approve,
 *   .../{id}/reject and .../{id}/cancel.
 * - Demo: the sample requests; nothing is stored.
 *
 * A deduction linked to a purchase settles part of that bill; one without only lowers what the firm
 * owes the farmer. Nothing changes until the owner approves it.
 */

export type DeductionStatus = 'pending' | 'approved' | 'rejected' | 'cancelled'
export const DEDUCTION_STATUSES: DeductionStatus[] = ['pending', 'approved', 'rejected', 'cancelled']

export type Deduction = {
  id: string
  /** The request date. */
  date: string
  farmer: { id: string; name: string; village: string } | null
  purchase: { id: string; number: string } | null
  amount: Decimal
  reason: string
  status: DeductionStatus
  requestedBy: string
  /** Who approved or rejected it, with their note. */
  decidedBy: string
  note: string
  /** The date it was posted on, once approved: the request date, or a later one when that was locked. */
  effectiveDate: string | null
  cancelledBy: string
  cancelReason: string
}

export type DeductionFilters = { from: string; to: string; farmer: string; purchase: string; status: string; q: string }
export const NO_DEDUCTION_FILTERS: DeductionFilters = { from: '', to: '', farmer: '', purchase: '', status: '', q: '' }
/** `pendingCount` and `pendingAmount` are the firm's, whatever the filters. */
export type DeductionList = { items: Deduction[]; total: number; pendingCount: number; pendingAmount: Decimal }

export type DeductionInput = { farmerId: string; date: string; amount: string; reason: string; purchaseId: string }

export const DEDUCTIONS_PAGE_SIZE = 50

/**
 * Whether approving needs a date other than the request date: the request date is on or before the
 * lock date (PRD 12.6).
 */
export function requestDateLocked(d: Pick<Deduction, 'date'>, lockDate: string | null | undefined): boolean {
  return Boolean(lockDate && d.date <= lockDate)
}

/**
 * The first date a deduction can be posted on: its request date when open, otherwise the day after the
 * lock date. Null when that is after today (nothing open yet).
 */
export function firstOpenDate(d: Pick<Deduction, 'date'>, lockDate: string | null | undefined, today: string): string | null {
  if (!requestDateLocked(d, lockDate)) return d.date
  const next = dayAfter(lockDate!)
  return next > today ? null : next
}

export function dayAfter(isoDate: string): string {
  const d = new Date(`${isoDate}T00:00:00Z`)
  d.setUTCDate(d.getUTCDate() + 1)
  return d.toISOString().slice(0, 10)
}

const keys = {
  list: (firmId: string | undefined, f: DeductionFilters, page: number, size: number) => ['deductions', firmId, f, page, size] as const,
}

export function useDeductions(firmId: string | undefined, filters: DeductionFilters, page = 1, size = DEDUCTIONS_PAGE_SIZE) {
  return useQuery({
    queryKey: keys.list(firmId, filters, page, size),
    queryFn: () => source.list(filters, page, size),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

/** After a request or a decision: the register, the farmer's balance and ledger, and the purchase it settles. */
async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all(['deductions', 'farmers', 'farmer-payments', 'purchases'].map((k) =>
    queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  return value
}

/** Each takes an idempotency key (`newActionKey()`), made once per user action and sent again on a retry. */
/** Every deduction that matches, for a file. */
export const loadAllDeductions = async (filters: DeductionFilters) => (await source.list(filters, 'all', 0)).items

export const deductionsApi = {
  /** Any member: it waits for the owner. */
  request: (firmId: string, input: DeductionInput, key: string) => changed(firmId, source.request(input, key)),
  /** Owner only. `effectiveDate` only when the request date is locked. */
  approve: (firmId: string, id: string, effectiveDate: string | null, note: string, key: string) =>
    changed(firmId, source.approve(id, effectiveDate, note, key)),
  /** Owner only: nothing is posted. */
  reject: (firmId: string, id: string, note: string, key: string) => changed(firmId, source.reject(id, note, key)),
  /** Owner only: an approved one is reversed. */
  cancel: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancel(id, reason, key)),
}

type Source = {
  list(f: DeductionFilters, page: PageNo, size: number): Promise<DeductionList>
  request(input: DeductionInput, key: string): Promise<Deduction>
  approve(id: string, effectiveDate: string | null, note: string, key: string): Promise<Deduction>
  reject(id: string, note: string, key: string): Promise<Deduction>
  cancel(id: string, reason: string, key: string): Promise<Deduction>
}

const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

export type DeductionWire = {
  id: string; requestDate: string; farmer: { id: string; name: string; village: string | null } | null
  purchase: { id: string; number: string } | null; amount: string; reason: string
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'; requestedBy: string | null; decidedBy: string | null
  decisionNote: string | null; effectiveDate: string | null; cancelledBy: string | null; cancelReason: string | null
}

export const deductionFromWire = (w: DeductionWire): Deduction => ({
  id: w.id, date: w.requestDate,
  farmer: w.farmer && { id: w.farmer.id, name: w.farmer.name, village: w.farmer.village ?? '' },
  purchase: w.purchase, amount: new Decimal(w.amount), reason: w.reason, status: w.status.toLowerCase() as DeductionStatus,
  requestedBy: w.requestedBy ?? '', decidedBy: w.decidedBy ?? '', note: w.decisionNote ?? '', effectiveDate: w.effectiveDate,
  cancelledBy: w.cancelledBy ?? '', cancelReason: w.cancelReason ?? '',
})

export const listQuery = (f: DeductionFilters, page: PageNo, size: number) => {
  const p = pageParams(page, size)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.farmer) p.set('farmerId', f.farmer)
  if (f.purchase) p.set('purchaseId', f.purchase)
  if (f.status) p.set('status', f.status.toUpperCase())
  if (f.q.trim()) p.set('q', f.q.trim())
  return p.toString()
}

const PATH = '/api/v1/farmer-deductions'

const backend: Source = {
  list: async (f, page, size) => {
    const w = await apiGet<{ items: DeductionWire[]; total: number; pendingCount: number; pendingAmount: string }>(
      `${PATH}?${listQuery(f, page, size)}`)
    return { items: w.items.map(deductionFromWire), total: w.total, pendingCount: w.pendingCount, pendingAmount: new Decimal(w.pendingAmount) }
  },
  request: async (i, key) => deductionFromWire(await apiSend<DeductionWire>('POST', PATH, {
    farmerId: i.farmerId, requestDate: i.date, amount: i.amount.trim(), reason: i.reason.trim(), purchaseId: i.purchaseId || null,
  }, { idempotencyKey: key })),
  approve: async (id, effectiveDate, note, key) => deductionFromWire(await apiSend<DeductionWire>('POST', `${PATH}/${id}/approve`,
    { effectiveDate, note: orNull(note) }, { idempotencyKey: key })),
  reject: async (id, note, key) => deductionFromWire(await apiSend<DeductionWire>('POST', `${PATH}/${id}/reject`,
    { note: orNull(note) }, { idempotencyKey: key })),
  cancel: async (id, reason, key) => deductionFromWire(await apiSend<DeductionWire>('POST', `${PATH}/${id}/cancel`,
    { reason }, { idempotencyKey: key })),
}

// ====================================================================== demo

const notSaved = () => new ApiError(400, 'DEMO_NOT_SAVED', 'Not saved in the design preview.', [], null)

const demoRows: Deduction[] = deductionRequests.map((d) => {
  const f = sampleFarmers.find((x) => x.id === d.farmerId)
  const p = d.purchaseId ? samplePurchases.find((x) => x.id === d.purchaseId) : undefined
  return {
    id: d.id, date: d.date, farmer: f ? { id: f.id, name: f.name, village: f.village } : null,
    purchase: p ? { id: p.id, number: p.billNo ?? '' } : null, amount: d.amount, reason: d.reason, status: d.status,
    requestedBy: d.requestedBy, decidedBy: d.decidedBy ?? '', note: '', effectiveDate: d.status === 'approved' ? d.date : null,
    cancelledBy: '', cancelReason: '',
  }
})

const demo: Source = {
  list: async (f, page, size) => {
    const q = f.q.trim().toLowerCase()
    const found = demoRows.filter((d) => (!f.from || d.date >= f.from) && (!f.to || d.date <= f.to)
      && (!f.farmer || d.farmer?.id === f.farmer) && (!f.purchase || d.purchase?.id === f.purchase)
      && (!f.status || d.status === f.status)
      && (!q || [d.farmer?.name ?? '', d.reason].some((x) => x.toLowerCase().includes(q))))
      .sort((a, b) => b.date.localeCompare(a.date))
    const pending = demoRows.filter((d) => d.status === 'pending')
    return { items: pageOf(found, page, size), total: found.length, pendingCount: pending.length,
      pendingAmount: pending.reduce((s, d) => s.plus(d.amount), new Decimal(0)) }
  },
  // Design preview: nothing is stored; the dialogs say so.
  request: async () => { throw notSaved() },
  approve: async () => { throw notSaved() },
  reject: async () => { throw notSaved() },
  cancel: async () => { throw notSaved() },
}

const source: Source = USE_BACKEND ? backend : demo
