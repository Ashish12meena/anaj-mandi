/**
 * STATIC DESIGN DATA - the audit log (PRD 20.1): built from the sample records so every event
 * points at something that exists, plus a few settings, user and print events. Read-only.
 */
import { clients, farmers, firms } from './data'
import { deductionRequests, farmerPayments, purchases } from './transactions'
import { clientReceipts, sales } from './stock'
import { lockHistory } from './settings'

export type AuditRecordType = 'purchase' | 'sale' | 'farmer_payment' | 'client_receipt' | 'deduction' | 'settings' | 'user' | 'lock' | 'opening_balance' | 'bill'
export type AuditAction = 'created' | 'confirmed' | 'cancelled' | 'changed' | 'approved' | 'printed' | 'locked' | 'deactivated' | 'recorded'

export type AuditEvent = {
  id: string
  at: string
  user: string
  recordType: AuditRecordType
  action: AuditAction
  /** Bill / voucher number or setting name: data, shown as entered. */
  ref: string
  party?: string
  to?: string
  changes?: { field: string; old: string; new: string }[]
  reason?: string
}

const farmerName = (id: string) => farmers.find((f) => f.id === id)?.name
const clientName = (id: string) => clients.find((c) => c.id === id)?.name
const at = (date: string, time: string) => `${date}T${time}:00+05:30`

const events: Omit<AuditEvent, 'id'>[] = [
  ...purchases.filter((p) => p.status !== 'draft').flatMap((p) => [
    { at: p.confirmedAt!, user: p.confirmedBy!, recordType: 'purchase' as const, action: 'confirmed' as const, ref: p.billNo!, party: farmerName(p.farmerId), to: `/purchases/${p.id}`,
      changes: [{ field: 'status', old: 'draft', new: 'confirmed' }] },
    ...(p.status === 'cancelled' ? [{ at: at(p.date, '18:30'), user: 'Ramesh Kumar', recordType: 'purchase' as const, action: 'cancelled' as const, ref: p.billNo!, party: farmerName(p.farmerId), to: `/purchases/${p.id}`,
      changes: [{ field: 'status', old: 'confirmed', new: 'cancelled' }], reason: p.cancelReason }] : []),
  ]),
  ...sales.filter((s) => s.status !== 'draft').flatMap((s) => [
    { at: s.confirmedAt!, user: s.confirmedBy!, recordType: 'sale' as const, action: 'confirmed' as const, ref: s.saleNo!, party: clientName(s.clientId), to: `/sales/${s.id}`,
      changes: [{ field: 'status', old: 'draft', new: 'confirmed' }] },
    ...(s.status === 'cancelled' ? [{ at: at(s.date, '19:00'), user: 'Ramesh Kumar', recordType: 'sale' as const, action: 'cancelled' as const, ref: s.saleNo!, party: clientName(s.clientId), to: `/sales/${s.id}`,
      changes: [{ field: 'status', old: 'confirmed', new: 'cancelled' }], reason: s.cancelReason }] : []),
  ]),
  ...farmerPayments.map((p, i) => ({ at: at(p.date, `1${i % 8}:15`), user: i % 2 ? 'Sunil (staff)' : 'Ramesh Kumar', recordType: 'farmer_payment' as const, action: 'recorded' as const, ref: p.voucherNo, party: farmerName(p.farmerId), to: `/farmer-payments?q=${p.voucherNo}` })),
  ...clientReceipts.map((r) => ({ at: at(r.date, '12:40'), user: 'Ramesh Kumar', recordType: 'client_receipt' as const, action: 'recorded' as const, ref: r.voucherNo, party: clientName(r.clientId), to: `/client-receipts?q=${r.voucherNo}` })),
  ...deductionRequests.flatMap((d) => [
    { at: at(d.date, '10:05'), user: d.requestedBy, recordType: 'deduction' as const, action: 'created' as const, ref: d.reason, party: farmerName(d.farmerId), to: `/farmers/${d.farmerId}?tab=deductions` },
    ...(d.status === 'approved' ? [{ at: at(d.date, '17:20'), user: d.decidedBy!, recordType: 'deduction' as const, action: 'approved' as const, ref: d.reason, party: farmerName(d.farmerId), to: `/farmers/${d.farmerId}?tab=deductions`,
      changes: [{ field: 'status', old: 'pending', new: 'approved' }] }] : []),
  ]),
  { at: at(firms[0].goLiveDate, '09:30'), user: 'Ramesh Kumar', recordType: 'opening_balance', action: 'created', ref: 'Opening balances', to: '/settings/opening-balances' },
  ...lockHistory.map((l) => ({ at: l.at, user: l.user, recordType: 'lock' as const, action: 'locked' as const, ref: 'Books locked up to', changes: [{ field: 'lockDate', old: l.from ?? '–', new: l.to }] })),
  { at: at('2026-11-01', '09:10'), user: 'Ramesh Kumar', recordType: 'settings', action: 'changed', ref: 'Khanna · Loading', to: '/settings/mandis',
    changes: [{ field: 'rate', old: '₹2.50 per qtl (to 31-10-2026)', new: '₹3 per qtl (from 01-11-2026)' }], reason: 'New labour contract' },
  { at: at('2026-11-09', '11:00'), user: 'Ramesh Kumar', recordType: 'user', action: 'deactivated', ref: 'Harpal Singh', to: '/settings/users',
    changes: [{ field: 'access', old: 'active', new: 'deactivated' }] },
  { at: at('2026-11-28', '16:20'), user: 'Ramesh Kumar', recordType: 'bill', action: 'printed', ref: 'P/2026-27/0111', party: 'Gurpreet Singh', to: '/purchases/u10',
    changes: [{ field: 'print', old: '', new: 'Hindi · A4' }] },
]

export const auditEvents: AuditEvent[] = events
  .sort((a, b) => b.at.localeCompare(a.at))
  .map((e, i) => ({ ...e, id: `ev${i + 1}` }))

export const auditUsers = [...new Set(auditEvents.map((e) => e.user))].sort()
