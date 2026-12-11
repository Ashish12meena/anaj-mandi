/**
 * STATIC DESIGN DATA - the audit log (PRD 20.1): built from the sample records so every event
 * points at something that exists, plus a few settings, user and print events. Read-only.
 * Uses the backend's words (GET /api/v1/audit-log): action, record type and entity in lower case.
 */
import { clients, farmers, firms } from './data'
import { deductionRequests, farmerPayments, purchases } from './transactions'
import { clientReceipts, sales } from './stock'
import { lockHistory } from './settings'

export type DemoAuditEvent = {
  key: string
  at: string
  user: string
  action: string
  type: string
  entity: string
  /** Bill / voucher number or name: data, shown as entered. Null for a draft. */
  ref: string | null
  party: string | null
  to: string | null
  changes: { field: string; before: string | null; after: string | null }[]
  reason: string | null
}

const farmerName = (id: string) => farmers.find((f) => f.id === id)?.name ?? null
const clientName = (id: string) => clients.find((c) => c.id === id)?.name ?? null
const at = (date: string, time: string) => `${date}T${time}:00+05:30`
const status = (before: string, after: string) => [{ field: 'status', before, after }]

type Event = Omit<DemoAuditEvent, 'key' | 'changes' | 'reason' | 'party' | 'to'>
  & Partial<Pick<DemoAuditEvent, 'changes' | 'reason' | 'party' | 'to'>>

const events: Event[] = [
  ...purchases.filter((p) => p.status !== 'draft').flatMap((p): Event[] => [
    { at: p.confirmedAt!, user: p.confirmedBy!, type: 'purchase', entity: 'purchase', action: 'confirm', ref: p.billNo, party: farmerName(p.farmerId),
      to: `/purchases/${p.id}`, changes: status('draft', 'confirmed') },
    ...(p.status === 'cancelled' ? [{ at: at(p.date, '18:30'), user: 'Ramesh Kumar', type: 'purchase', entity: 'purchase', action: 'cancel', ref: p.billNo,
      party: farmerName(p.farmerId), to: `/purchases/${p.id}`, changes: status('confirmed', 'cancelled'), reason: p.cancelReason ?? null }] : []),
  ]),
  ...sales.filter((s) => s.status !== 'draft').flatMap((s): Event[] => [
    { at: s.confirmedAt!, user: s.confirmedBy!, type: 'sale', entity: 'sale', action: 'confirm', ref: s.saleNo, party: clientName(s.clientId),
      to: `/sales/${s.id}`, changes: status('draft', 'confirmed') },
    ...(s.status === 'cancelled' ? [{ at: at(s.date, '19:00'), user: 'Ramesh Kumar', type: 'sale', entity: 'sale', action: 'cancel', ref: s.saleNo,
      party: clientName(s.clientId), to: `/sales/${s.id}`, changes: status('confirmed', 'cancelled'), reason: s.cancelReason ?? null }] : []),
  ]),
  ...farmerPayments.map((p, i): Event => ({ at: at(p.date, `1${i % 8}:15`), user: i % 2 ? 'Sunil (staff)' : 'Ramesh Kumar', type: 'farmer_payment',
    entity: 'payment', action: 'create', ref: p.voucherNo, party: farmerName(p.farmerId), to: `/farmer-payments?q=${p.voucherNo}` })),
  ...clientReceipts.map((r): Event => ({ at: at(r.date, '12:40'), user: 'Ramesh Kumar', type: 'client_receipt', entity: 'receipt', action: 'create',
    ref: r.voucherNo, party: clientName(r.clientId), to: `/client-receipts?q=${r.voucherNo}` })),
  ...deductionRequests.flatMap((d): Event[] => [
    { at: at(d.date, '10:05'), user: d.requestedBy, type: 'deduction', entity: 'farmer_adjustment_request', action: 'create', ref: null,
      party: farmerName(d.farmerId), to: `/farmers/${d.farmerId}?tab=deductions`, changes: [{ field: 'reason', before: null, after: d.reason }] },
    ...(d.status === 'approved' ? [{ at: at(d.date, '17:20'), user: d.decidedBy!, type: 'deduction', entity: 'farmer_adjustment_request', action: 'approve',
      ref: null, party: farmerName(d.farmerId), to: `/farmers/${d.farmerId}?tab=deductions`, changes: status('pending', 'approved') }] : []),
  ]),
  { at: at(firms[0].goLiveDate, '09:30'), user: 'Ramesh Kumar', type: 'opening_balance', entity: 'opening_balance_entry', action: 'create', ref: 'Cash',
    to: '/settings/opening-balances' },
  ...lockHistory.map((l): Event => ({ at: l.at, user: l.user, type: 'lock', entity: 'firm', action: 'lock', ref: firms[0].name, to: '/settings/lock-date',
    changes: [{ field: 'lockDate', before: l.from, after: l.to }] })),
  { at: at('2026-11-01', '09:10'), user: 'Ramesh Kumar', type: 'settings', entity: 'charge_rule', action: 'create', ref: 'Loading', party: 'Khanna',
    to: '/settings/mandis', changes: [{ field: 'rate', before: '2.50', after: '3' }, { field: 'effectiveFrom', before: null, after: '2026-11-01' }],
    reason: 'New labour contract' },
  { at: at('2026-11-09', '11:00'), user: 'Ramesh Kumar', type: 'user', entity: 'firm_membership', action: 'update', ref: 'Harpal Singh', to: '/settings/users',
    changes: [{ field: 'status', before: 'active', after: 'deactivated' }] },
  { at: at('2026-11-28', '16:20'), user: 'Ramesh Kumar', type: 'purchase', entity: 'purchase', action: 'print', ref: 'P/2026-27/0111', party: 'Gurpreet Singh',
    to: '/purchases/u10', changes: [{ field: 'language', before: null, after: 'HI' }, { field: 'format', before: null, after: 'A4' }] },
]

export const auditEvents: DemoAuditEvent[] = events
  .sort((a, b) => b.at.localeCompare(a.at))
  .map((e, i) => ({ party: null, to: null, changes: [], reason: null, ...e, key: `ev${i + 1}` }))

export const auditUsers = [...new Set(auditEvents.map((e) => e.user))].sort()
