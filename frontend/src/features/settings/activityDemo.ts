import Decimal from 'decimal.js'
import { auditEvents, auditUsers, type DemoAuditEvent } from '@/mocks/audit'
import { farmerPayments, purchases } from '@/mocks/transactions'
import { clientReceipts, sales } from '@/mocks/stock'
import type { Activity, ActivityCount, PersonActivity } from './activity'

/** Settings -> Activity in the design preview: the sample events counted by the server's rule. */

const CREATED: Record<string, Activity> = {
  purchase: 'purchase_drafted', sale: 'sale_drafted', stock_receipt: 'stock_received', stock_transfer: 'stock_transferred',
  stock_adjustment: 'stock_adjusted', stock_bag_correction: 'stock_adjusted', payment: 'farmer_paid', receipt: 'client_received',
  expense: 'expense_recorded', money_transfer: 'money_moved', owner_money: 'money_moved', farmer_adjustment_request: 'deduction_requested',
}
const SETTINGS = new Set(['firm', 'godown', 'crop', 'firm_mandi', 'charge_rule', 'weight_deduction_rule', 'rounding_rule', 'mandi_crop_default',
  'firm_membership', 'firm_role', 'financial_year_closure', 'opening_balance_entry', 'money_account'])

/** The same rule as ACTIVITY in the backend's AuditLogRepositoryAdapter. */
export function activityOf({ entity, action }: Pick<DemoAuditEvent, 'entity' | 'action'>): Activity {
  if (action === 'cancel') return 'cancelled'
  if (action === 'override' || action === 'remove_line') return 'charge_overridden'
  if (action === 'print') return 'printed'
  if (action === 'export') return 'exported'
  if (action === 'create' && CREATED[entity]) return CREATED[entity]
  if (action === 'confirm' && entity === 'purchase') return 'purchase_confirmed'
  if (action === 'confirm' && entity === 'sale') return 'sale_confirmed'
  if (entity === 'farmer_adjustment_request' && (action === 'approve' || action === 'reject')) return 'deduction_decided'
  if (entity === 'party') return 'party_changed'
  return SETTINGS.has(entity) ? 'settings_changed' : 'other'
}

/** The amount of the record, or null when it has none or was cancelled since. */
function valueOf(e: DemoAuditEvent): Decimal | null {
  switch (activityOf(e)) {
    case 'purchase_confirmed': return purchases.find((p) => p.billNo === e.ref && p.status === 'confirmed')?.netPayable ?? null
    case 'sale_confirmed': return sales.find((s) => s.saleNo === e.ref && s.status === 'confirmed')?.netReceivable ?? null
    case 'farmer_paid': return farmerPayments.find((p) => p.voucherNo === e.ref)?.amount ?? null
    case 'client_received': return clientReceipts.find((r) => r.voucherNo === e.ref)?.amount ?? null
    default: return null
  }
}

/** India date of an instant, as YYYY-MM-DD. */
const indiaDate = (iso: string) => new Date(iso).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' })

export async function demoActivity(from: string, to: string): Promise<PersonActivity[]> {
  return auditUsers.map((name) => {
    const theirs = auditEvents.filter((e) => e.user === name)
    const counts: Partial<Record<Activity, ActivityCount>> = {}
    for (const e of theirs.filter((x) => indiaDate(x.at) >= from && indiaDate(x.at) <= to)) {
      const kind = activityOf(e)
      const value = valueOf(e)
      const so = counts[kind] ?? { count: 0, value: null }
      counts[kind] = { count: so.count + 1, value: value ? new Decimal(value).plus(so.value ?? 0) : so.value }
    }
    return { memberId: name, name, role: name === 'Ramesh Kumar' ? 'owner' : 'staff', active: true, latestEntry: theirs[0]?.at ?? null, counts }
  })
}
