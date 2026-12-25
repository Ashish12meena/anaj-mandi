import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import type { TFunction } from 'i18next'
import { USE_BACKEND } from '@/app/config'
import { apiGet } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { toGrid, type Column, type Grid } from '@/features/export/grid'
import { formatDateTime } from '@/utils/format'
import { demoActivity } from './activityDemo'

/**
 * What each person of the firm did in a period (docs/permissions-plan.md, "Activity per user"), counted from
 * the audit log, for both modes (app/config.ts). Whoever may see the audit log may see this.
 *
 * - Backend: GET /api/v1/activity?from&to. Every entry is exactly one kind, and the audit log takes the same
 *   kind as a filter, so each number opens as many entries as it says.
 * - Demo: counted from the sample events.
 */

/** The server's AuditActivity, in the order shown. */
export const ACTIVITIES = ['purchase_drafted', 'purchase_confirmed', 'sale_drafted', 'sale_confirmed', 'stock_received', 'stock_transferred',
  'stock_adjusted', 'farmer_paid', 'client_received', 'expense_recorded', 'money_moved', 'deduction_requested', 'deduction_decided',
  'cancelled', 'charge_overridden', 'printed', 'exported', 'party_changed', 'settings_changed', 'other'] as const
export type Activity = (typeof ACTIVITIES)[number]

/** The table's columns: which kinds stand together. */
export const ACTIVITY_COLUMNS: { key: string; kinds: Activity[] }[] = [
  { key: 'purchases', kinds: ['purchase_confirmed', 'purchase_drafted'] },
  { key: 'sales', kinds: ['sale_confirmed', 'sale_drafted'] },
  { key: 'stock', kinds: ['stock_received', 'stock_transferred', 'stock_adjusted'] },
  { key: 'money', kinds: ['farmer_paid', 'client_received', 'expense_recorded', 'money_moved'] },
  { key: 'corrections', kinds: ['cancelled', 'charge_overridden', 'deduction_requested', 'deduction_decided'] },
  { key: 'other', kinds: ['party_changed', 'settings_changed', 'printed', 'exported', 'other'] },
]

/** Kinds whose records have an amount. */
const VALUED = new Set<Activity>(['purchase_confirmed', 'sale_confirmed', 'farmer_paid', 'client_received', 'expense_recorded', 'money_moved'])

export type ActivityCount = { count: number; /** Without records cancelled since; null when there is none. */ value: Decimal | null }
export type PersonActivity = {
  memberId: string
  name: string
  role: Role
  active: boolean
  /** Latest recorded action ever, not only in the period (ISO). */
  latestEntry: string | null
  counts: Partial<Record<Activity, ActivityCount>>
}

export const entriesOf = (p: PersonActivity) => Object.values(p.counts).reduce((n, c) => n + c.count, 0)

export function useActivity(firmId: string | undefined, from: string, to: string) {
  return useQuery({
    queryKey: ['audit-log', firmId, 'activity', from, to] as const,
    queryFn: () => fetchActivity(from, to),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

type Wire = {
  people: {
    memberId: string; name: string; role: 'OWNER' | 'STAFF'; status: string; latestEntry: string | null
    counts: { activity: string; count: number; value: string | null }[]
  }[]
}

async function backend(from: string, to: string): Promise<PersonActivity[]> {
  const w = await apiGet<Wire>(`/api/v1/activity?${new URLSearchParams({ from, to })}`)
  return w.people.map((p) => ({
    memberId: p.memberId, name: p.name, role: p.role.toLowerCase() as Role, active: p.status === 'ACTIVE', latestEntry: p.latestEntry,
    counts: Object.fromEntries(p.counts.map((c) => [c.activity.toLowerCase(), { count: c.count, value: c.value === null ? null : new Decimal(c.value) }])),
  }))
}

export const fetchActivity = USE_BACKEND ? backend : demoActivity

// ------------------------------------------------------------------ periods

export type Period = { from: string; to: string }

const shift = (iso: string, days: number) => new Date(Date.parse(`${iso}T00:00:00Z`) + days * 86_400_000).toISOString().slice(0, 10)

/** The quick choices; a week starts on Monday. All end today. */
export function periods(today: string): Record<'today' | 'week' | 'month', Period> {
  const weekday = (new Date(`${today}T00:00:00Z`).getUTCDay() + 6) % 7
  return {
    today: { from: today, to: today },
    week: { from: shift(today, -weekday), to: today },
    month: { from: `${today.slice(0, 7)}-01`, to: today },
  }
}

/** The audit log with exactly the entries behind a number; no kind = everything the person did. */
export function entriesPath(memberId: string, { from, to }: Period, kind?: Activity) {
  return `/settings/audit-log?${new URLSearchParams({ user: memberId, from, to, ...(kind && { activity: kind }) })}`
}

/** One row per person, every kind with its own column. */
export function activityGrid(t: TFunction, people: PersonActivity[]): Grid {
  return toGrid<PersonActivity>([
    { header: t('users.columns.name'), value: (p) => p.name },
    { header: t('users.columns.role'), value: (p) => t(`shell.roles.${p.role}`) },
    { header: t('activity.latestEntry'), value: (p) => p.latestEntry && formatDateTime(p.latestEntry) },
    { header: t('activity.entries'), type: 'count', total: true, value: entriesOf },
    ...ACTIVITIES.flatMap((kind): Column<PersonActivity>[] => [
      { header: t(`activity.kinds.${kind}`), type: 'count', total: true, value: (p) => p.counts[kind]?.count ?? 0 },
      ...(VALUED.has(kind)
        ? [{ header: `${t(`activity.kinds.${kind}`)} (₹)`, type: 'money' as const, total: true, value: (p: PersonActivity) => p.counts[kind]?.value }] : []),
    ]),
  ], people)
}
