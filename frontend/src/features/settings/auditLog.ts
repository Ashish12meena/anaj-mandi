import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { apiGet } from '@/services/api/client'
import { activityOf } from './activityDemo'
import { auditEvents as sampleEvents, auditUsers as sampleUsers } from '@/mocks/audit'

/**
 * The firm's audit log (PRD 20.1, guideline 8.22), for both modes (app/config.ts). Read-only.
 *
 * - Backend: GET /api/v1/audit-log, owner only: one page, newest first, filtered by dates (India
 *   time), person, record type and action. Each entry names its record and says where to open it.
 * - Demo: the sample events; filtered and paged here.
 */

/** Stored actions, as the filter offers them (platform-only ones never reach a firm's log). */
export const AUDIT_ACTIONS = ['create', 'update', 'delete', 'confirm', 'cancel', 'approve', 'reject', 'override', 'remove_line', 'print',
  'export', 'lock', 'unlock', 'year_close', 'apply_standard'] as const
export type AuditAction = (typeof AUDIT_ACTIONS)[number]

/** Record groups, as the filter offers them. */
export const AUDIT_TYPES = ['purchase', 'sale', 'farmer_payment', 'client_receipt', 'deduction', 'expense', 'stock', 'cash_bank',
  'opening_balance', 'party', 'settings', 'user', 'lock', 'export'] as const
export type AuditRecordType = (typeof AUDIT_TYPES)[number] | 'other'

export type AuditChange = { field: string; before: string | null; after: string | null }

export type AuditEvent = {
  /** Only for React lists: entries have no id of their own on the wire. */
  key: string
  at: string
  user: string | null
  action: string
  type: AuditRecordType
  /** The precise kind of record, e.g. charge_rule; translated under audit.entities. */
  entity: string
  /** Bill / voucher number or name: data, shown as entered. Null for a draft or a record that is gone. */
  ref: string | null
  party: string | null
  /** In-app path to open the record, or null. */
  to: string | null
  changes: AuditChange[]
  reason: string | null
}

export type AuditMember = { id: string; name: string }
/** activity: a kind counted on the Activity screen (activity.ts), whose numbers open this log. */
export type AuditFilters = { from: string; to: string; user: string; type: string; action: string; activity: string }
export type AuditLog = { items: AuditEvent[]; total: number; members: AuditMember[] }

export const AUDIT_PAGE_SIZE = 25

export function useAuditLog(firmId: string | undefined, filters: AuditFilters, page: number) {
  return useQuery({
    queryKey: ['audit-log', firmId, filters, page] as const,
    queryFn: () => fetchAuditLog(filters, page),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

// ------------------------------------------------------------------ backend

type LinkWire = { page: string; id: string | null; search: string | null }
type EventWire = Omit<AuditEvent, 'key' | 'to' | 'action' | 'type'> & { action: string; type: string; link: LinkWire | null }

/** Where each screen the backend names lives in the app. */
export function linkPath(link: LinkWire | null): string | null {
  if (!link) return null
  const q = link.search ? `?q=${encodeURIComponent(link.search)}` : ''
  switch (link.page) {
    case 'purchase': return link.id ? `/purchases/${link.id}` : null
    case 'sale': return link.id ? `/sales/${link.id}` : null
    case 'farmer': return link.id ? `/farmers/${link.id}` : null
    case 'client': return link.id ? `/clients/${link.id}` : null
    case 'farmer_deductions': return link.id ? `/farmers/${link.id}?tab=deductions` : '/farmer-deductions'
    case 'farmer_payments': return `/farmer-payments${q}`
    case 'client_receipts': return `/client-receipts${q}`
    case 'expenses': return `/expenses${q}`
    case 'cash_bank': return '/cash-bank'
    case 'stock_movements': return '/stock-movements'
    case 'opening_balances': return '/settings/opening-balances'
    case 'godowns': return '/godowns'
    case 'crops': return '/settings/crops'
    case 'mandis': return '/settings/mandis'
    case 'firm_settings': return '/settings/firm'
    case 'lock_date': return '/settings/lock-date'
    case 'users': return '/settings/users'
    default: return null
  }
}

async function backend(f: AuditFilters, page: number): Promise<AuditLog> {
  const params = new URLSearchParams({ page: String(page), size: String(AUDIT_PAGE_SIZE) })
  if (f.from) params.set('from', f.from)
  if (f.to) params.set('to', f.to)
  if (f.user) params.set('memberId', f.user)
  if (f.type) params.set('type', f.type.toUpperCase())
  if (f.action) params.set('action', f.action.toUpperCase())
  if (f.activity) params.set('activity', f.activity.toUpperCase())
  const w = await apiGet<{ items: EventWire[]; total: number; members: AuditMember[] }>(`/api/v1/audit-log?${params}`)
  return {
    total: w.total,
    members: w.members,
    items: w.items.map((e, i) => ({
      key: `${page}-${i}-${e.at}`, at: e.at, user: e.user, action: e.action.toLowerCase(), type: e.type.toLowerCase() as AuditRecordType,
      entity: e.entity, ref: e.ref, party: e.party, to: linkPath(e.link), changes: e.changes, reason: e.reason,
    })),
  }
}

// ------------------------------------------------------------------ demo

/** India date of an instant, as YYYY-MM-DD. */
const indiaDate = (iso: string) => new Date(iso).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' })

async function demo(f: AuditFilters, page: number): Promise<AuditLog> {
  const rows = sampleEvents.filter((e) => (!f.from || indiaDate(e.at) >= f.from) && (!f.to || indiaDate(e.at) <= f.to)
    && (!f.user || e.user === f.user) && (!f.type || e.type === f.type) && (!f.action || e.action === f.action)
    && (!f.activity || activityOf(e) === f.activity))
  return {
    total: rows.length,
    members: sampleUsers.map((name) => ({ id: name, name })),
    items: rows.slice((page - 1) * AUDIT_PAGE_SIZE, page * AUDIT_PAGE_SIZE).map((e) => ({ ...e, type: e.type as AuditRecordType })),
  }
}

/** One page of the log, from the backend or the sample events. */
export const fetchAuditLog = USE_BACKEND ? backend : demo
