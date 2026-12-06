import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { currentUser, firms as demoFirms, TODAY } from '@/mocks/data'
import { lockHistory } from '@/mocks/settings'
import { deductionRequests, purchases } from '@/mocks/transactions'
import { sales } from '@/mocks/stock'
import { demoSetLockDate } from './firmSettings'

/**
 * Lock date and financial year closing (PRD 20.4), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/lock; PUT /api/v1/lock {lockDate, reason}; POST /api/v1/lock/close-year
 *   {financialYear}. Any member reads; only an owner changes (OWNER_ONLY).
 * - Demo: the sample firm's lock date and history, kept in this browser tab, with the same rules and
 *   error codes: LOCK_DATE_IN_FUTURE, VALIDATION_FAILED (unlock without a reason), YEAR_NOT_ENDED,
 *   YEAR_ALREADY_CLOSED.
 *
 * A change also refreshes the firm settings (the lock date shows in the header and on Settings) and
 * the mandi rules (their first open date).
 */

export type LockChangeType = 'lock' | 'unlock' | 'year_close'

export type LockChange = {
  type: LockChangeType
  /** Lock date before the change; null = nothing was locked. */
  from: string | null
  /** Lock date after the change; null = the lock was removed. */
  to: string | null
  financialYear: string | null
  reason: string
  user: string
  /** ISO instant */
  at: string
}

export type OpenItems = { drafts: number; pendingDeductions: number; awaitingStock: number }

export type FinancialYear = {
  /** e.g. "2026-27" */
  financialYear: string
  from: string
  to: string
  /** The last day is past: the year can be closed. */
  ended: boolean
  closed: boolean
  closedAt: string | null
  closedBy: string | null
  /** Something dated in the year was added or cancelled after closing; its reports warn. */
  changedAfterClose: boolean
  openItems: OpenItems
}

export type LockStatus = {
  myRole: Role
  /** Business date in India: the latest possible lock date. */
  today: string
  goLiveDate: string
  lockDate: string | null
  /** From the go-live year to the current one, oldest first. */
  years: FinancialYear[]
  /** Newest first. */
  history: LockChange[]
}

const key = (firmId: string | undefined) => ['lock', firmId] as const

export function useLockStatus(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.get(firmId!), enabled: firmId !== undefined })
}

async function changed(firmId: string, status: LockStatus): Promise<LockStatus> {
  queryClient.setQueryData(key(firmId), status)
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: ['firm-settings', firmId] }),
    queryClient.invalidateQueries({ queryKey: ['mandi-rules', firmId] }),
    queryClient.invalidateQueries({ queryKey: ['opening-balances', firmId] }),
  ])
  return status
}

export const lockApi = {
  /** A later date locks; an earlier date or null unlocks and needs a reason. */
  async setLockDate(firmId: string, lockDate: string | null, reason: string): Promise<LockStatus> {
    return changed(firmId, await source.setLockDate(firmId, lockDate, reason))
  },
  async closeYear(firmId: string, financialYear: string): Promise<LockStatus> {
    return changed(firmId, await source.closeYear(firmId, financialYear))
  },
}

type Source = {
  get(firmId: string): Promise<LockStatus>
  setLockDate(firmId: string, lockDate: string | null, reason: string): Promise<LockStatus>
  closeYear(firmId: string, financialYear: string): Promise<LockStatus>
}

// ====================================================================== backend

type StatusWire = {
  myRole: 'OWNER' | 'STAFF'; today: string; goLiveDate: string; lockDate: string | null
  years: {
    financialYear: string; from: string; to: string; ended: boolean; closed: boolean; closedAt: string | null
    closedBy: string | null; changedAfterClose: boolean; openItems: OpenItems
  }[]
  history: {
    type: 'LOCK' | 'UNLOCK' | 'YEAR_CLOSE'; oldLockDate: string | null; newLockDate: string | null
    financialYear: string | null; reason: string | null; user: string | null; at: string
  }[]
}

function fromWire(w: StatusWire): LockStatus {
  return {
    myRole: w.myRole === 'OWNER' ? 'owner' : 'staff', today: w.today, goLiveDate: w.goLiveDate, lockDate: w.lockDate,
    years: w.years,
    history: w.history.map((h) => ({
      type: h.type.toLowerCase() as LockChangeType, from: h.oldLockDate, to: h.newLockDate, financialYear: h.financialYear,
      reason: h.reason ?? '', user: h.user ?? '', at: h.at,
    })),
  }
}

const backend: Source = {
  get: async () => fromWire(await apiGet<StatusWire>('/api/v1/lock')),
  setLockDate: async (_firmId, lockDate, reason) =>
    fromWire(await apiSend<StatusWire>('PUT', '/api/v1/lock', { lockDate, reason: reason.trim() || null })),
  closeYear: async (_firmId, financialYear) =>
    fromWire(await apiSend<StatusWire>('POST', '/api/v1/lock/close-year', { financialYear })),
}

// ====================================================================== demo

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)

type DemoBook = { closed: Map<string, { at: string; by: string; changedAfterClose: boolean }>; history: LockChange[] }
const books = new Map<string, DemoBook>()

/** The sample lock history belongs to the first sample firm (locked up to 31 Oct 2026). */
function book(firmId: string): DemoBook {
  let b = books.get(firmId)
  if (!b) {
    const history: LockChange[] = firmId === demoFirms[0].id
      ? lockHistory.map((h) => ({ type: 'lock', from: h.from, to: h.to, financialYear: null, reason: h.reason, user: h.user, at: h.at }))
      : []
    b = { closed: new Map(), history }
    books.set(firmId, b)
  }
  return b
}

const firmOf = (firmId: string) => demoFirms.find((f) => f.id === firmId) ?? demoFirms[0]
const startYear = (date: string) => Number(date.slice(0, 4)) - (Number(date.slice(5, 7)) < 4 ? 1 : 0)
const fyName = (y: number) => `${y}-${String((y + 1) % 100).padStart(2, '0')}`
const between = (date: string, from: string, to: string) => date >= from && date <= to

function demoStatus(firmId: string): LockStatus {
  const firm = firmOf(firmId)
  const b = book(firmId)
  const first = startYear(firm.goLiveDate)
  const years: FinancialYear[] = []
  for (let y = first; y <= Math.max(first, startYear(TODAY)); y++) {
    const from = `${y}-04-01`
    const to = `${y + 1}-03-31`
    const c = b.closed.get(fyName(y))
    years.push({
      financialYear: fyName(y), from, to, ended: TODAY > to, closed: Boolean(c), closedAt: c?.at ?? null,
      closedBy: c?.by ?? null, changedAfterClose: c?.changedAfterClose ?? false,
      openItems: {
        drafts: purchases.filter((p) => p.status === 'draft' && between(p.date, from, to)).length
          + sales.filter((s) => s.status === 'draft' && between(s.date, from, to)).length,
        pendingDeductions: deductionRequests.filter((d) => d.status === 'pending' && between(d.date, from, to)).length,
        awaitingStock: purchases.filter((p) => p.status === 'confirmed' && p.stockStatus !== 'received' && between(p.date, from, to)).length,
      },
    })
  }
  return { myRole: currentUser.role, today: TODAY, goLiveDate: firm.goLiveDate, lockDate: firm.lockDate, years, history: b.history }
}

function demoRecord(firmId: string, change: Omit<LockChange, 'user' | 'at'>) {
  const b = book(firmId)
  b.history = [{ ...change, user: currentUser.name, at: new Date().toISOString() }, ...b.history]
  demoSetLockDate(firmId, change.to)
}

const requireOwner = () => {
  if (currentUser.role !== 'owner') throw refuse(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.')
}

const demo: Source = {
  get: async (firmId) => demoStatus(firmId),
  setLockDate: async (firmId, lockDate, reason) => {
    requireOwner()
    const old = firmOf(firmId).lockDate
    if (lockDate && lockDate > TODAY) throw refuse(422, 'LOCK_DATE_IN_FUTURE', 'The lock date cannot be later than today.')
    if (old === lockDate) return demoStatus(firmId)
    const unlock = lockDate === null || (old !== null && lockDate < old)
    const why = reason.trim().replace(/\s+/g, ' ')
    if (unlock && !why) {
      throw new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.',
        [{ field: 'reason', code: 'REQUIRED', message: 'Give a reason for unlocking.' }], null)
    }
    demoRecord(firmId, { type: unlock ? 'unlock' : 'lock', from: old, to: lockDate, financialYear: null, reason: why })
    return demoStatus(firmId)
  },
  closeYear: async (firmId, financialYear) => {
    requireOwner()
    const year = demoStatus(firmId).years.find((y) => y.financialYear === financialYear)
    if (!year) {
      throw new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.',
        [{ field: 'financialYear', code: 'INVALID_VALUE', message: 'Choose a financial year of this firm.' }], null)
    }
    if (!year.ended) throw refuse(409, 'YEAR_NOT_ENDED', 'This financial year has not ended yet. It can be closed from 1 April.')
    if (year.closed) throw refuse(409, 'YEAR_ALREADY_CLOSED', 'This financial year is already closed.')
    book(firmId).closed.set(financialYear, { at: new Date().toISOString(), by: currentUser.name, changedAfterClose: false })
    const old = firmOf(firmId).lockDate
    const next = !old || old < year.to ? year.to : old
    demoRecord(firmId, { type: 'year_close', from: old, to: next, financialYear, reason: '' })
    return demoStatus(firmId)
  },
}

const source: Source = USE_BACKEND ? backend : demo
