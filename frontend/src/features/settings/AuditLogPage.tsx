import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'
import { Eye, History, UserRoundCheck, X } from 'lucide-react'
import { ListSkeleton } from '@/components/feedback/Skeleton'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge, type BadgeTone } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { FilterPanel } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatDateTime, formatKg, formatRate, formatRupees } from '@/utils/format'
import { AUDIT_ACTIONS, AUDIT_PAGE_SIZE, AUDIT_TYPES, useAuditLog, type AuditChange, type AuditEvent, type AuditFilters } from './auditLog'
import { ACTIVITIES } from './activity'
import { areaOf } from '@/features/auth/permissions'

const TONE: Record<string, BadgeTone> = {
  cancel: 'danger-outline', delete: 'danger-outline', reject: 'danger-outline', approve: 'success', confirm: 'primary',
  lock: 'warning', unlock: 'warning', year_close: 'warning', override: 'warning', remove_line: 'warning',
}
const FILTER_KEYS = ['from', 'to', 'user', 'type', 'action', 'activity'] as const

/** Audit log - guideline 8.22, PRD 20.1. Owner only, read-only: nothing here can be edited or deleted. */
export function AuditLogPage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const [open, setOpen] = useState<AuditEvent | null>(null)
  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as AuditFilters
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }
  const page = Math.max(1, Number(params.get('page') ?? 1))
  const goPage = (n: number) => { const next = new URLSearchParams(params); next.set('page', String(n)); setParams(next, { replace: true }) }

  const log = useAuditLog(firm.id, f, page)
  const rows = log.data?.items ?? []
  const total = log.data?.total ?? 0
  const members = log.data?.members ?? []
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const pages = Math.max(1, Math.ceil(total / AUDIT_PAGE_SIZE))

  return (
    <div className="space-y-6">
      <PageHeader title={t('audit.title')} description={t('audit.description')}
        actions={<ActionLink to="/settings/activity" className={buttonVariants({ variant: 'ghost' })}><UserRoundCheck aria-hidden="true" />{t('nav.activity')}</ActionLink>} />
      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-5" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <Field label={t('audit.columns.user')}>
            <Select value={f.user} onChange={(e) => set('user', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>{members.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
            </Select>
          </Field>
          <Field label={t('audit.columns.type')}>
            <Select value={f.type} onChange={(e) => set('type', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>{AUDIT_TYPES.map((x) => <option key={x} value={x}>{t(`audit.types.${x}`)}</option>)}
            </Select>
          </Field>
          <Field label={t('audit.columns.action')}>
            <Select value={f.action} onChange={(e) => set('action', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>{AUDIT_ACTIONS.map((x) => <option key={x} value={x}>{t(`audit.actions.${x}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {(ACTIVITIES as readonly string[]).includes(f.activity) && (
          <p className="flex flex-wrap items-center gap-2 border-b border-line px-4 py-2 text-sm">
            <span className="text-ink-secondary">{t('activity.showing')}</span>
            <strong>{t(`activity.kinds.${f.activity}`)}</strong>
            <Button size="sm" variant="ghost" onClick={() => set('activity', '')}><X aria-hidden="true" />{t('activity.showAll')}</Button>
          </p>
        )}

        {log.isError ? (
          <p className="px-4 py-6 text-sm text-danger" role="alert">{errorText(t, log.error)}</p>
        ) : log.isPending ? (
          <ListSkeleton />
        ) : rows.length === 0 ? (
          <EmptyState icon={History} message={anyFilter ? t('audit.noResults') : t('audit.empty')}
            action={anyFilter && <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>} />
        ) : (
          <Table>
            <THead><Tr>
              <Th>{t('audit.columns.when')}</Th><Th>{t('audit.columns.user')}</Th><Th>{t('audit.columns.action')}</Th><Th>{t('audit.columns.type')}</Th>
              <Th>{t('audit.columns.record')}</Th><Th optional>{t('audit.columns.reason')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
            </Tr></THead>
            <TBody>
              {rows.map((e) => (
                <Tr key={e.key}>
                  <Td className="tabular whitespace-nowrap">{formatDateTime(e.at)}</Td>
                  <Td className="whitespace-nowrap">{e.user ?? '–'}</Td>
                  <Td><Badge tone={TONE[e.action] ?? 'neutral'}>{actionLabel(t, e.action)}</Badge></Td>
                  <Td className="whitespace-nowrap">{entityLabel(t, e)}</Td>
                  <Td primary>{recordLabel(t, e)}{e.party && <span className="block text-xs text-ink-secondary">{e.party}</span>}</Td>
                  <Td optional className="max-w-64 text-ink-secondary">{e.reason ?? ''}</Td>
                  <Td actions className="text-right">
                    <Button size="sm" variant="ghost" onClick={() => setOpen(e)} aria-label={`${t('audit.details')} ${recordLabel(t, e)}`}>
                      <Eye aria-hidden="true" />{t('audit.details')}
                    </Button>
                  </Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
          <span>{t('audit.readOnly')} · {t('common.pageInfo', { page, pages, total })}</span>
          <span className="flex gap-2">
            <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
            <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
          </span>
        </div>
      </Panel>

      <Dialog
        open={open !== null}
        onOpenChange={(o) => !o && setOpen(null)}
        title={open ? `${actionLabel(t, open.action)} · ${entityLabel(t, open)}` : ''}
        description={open ? t('audit.by', { user: open.user ?? '–', when: formatDateTime(open.at) }) : ''}
        footer={open?.to && <ActionLink to={open.to} className={buttonVariants({ variant: 'secondary' })}>{t('audit.openRecord')}</ActionLink>}
      >
        {open && (
          <div className="space-y-4 text-sm">
            <p><span className="text-ink-secondary">{t('audit.columns.record')}: </span><strong>{recordLabel(t, open)}</strong>{open.party && ` · ${open.party}`}</p>
            {open.changes.length > 0 ? (
              <table className="w-full">
                <thead><tr className="text-left text-xs text-ink-secondary"><th className="py-1">{t('audit.field')}</th><th>{t('audit.old')}</th><th>{t('audit.new')}</th></tr></thead>
                <tbody className="divide-y divide-line">
                  {open.changes.map(ticksChanged).map((c) => (
                    <tr key={c.field} className="align-top">
                      <td className="py-2 pr-3 font-medium">{fieldLabel(t, c.field)}</td>
                      <td className="break-words py-2 pr-3 text-ink-secondary">{fieldValue(t, c.field, c.before)}</td>
                      <td className="break-words py-2">{fieldValue(t, c.field, c.after)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            ) : <p className="text-ink-secondary">{t('audit.noValues')}</p>}
            {open.reason && <p><span className="text-ink-secondary">{t('audit.columns.reason')}: </span>{open.reason}</p>}
          </div>
        )}
      </Dialog>
    </div>
  )
}

/** "netPayable" -> "Net payable", "PER_QTL" -> "Per qtl": for names and values the screen has no words for. */
function humanize(text: string) {
  const words = text.replace(/([a-z])([A-Z])/g, '$1 $2').replace(/_/g, ' ').toLowerCase()
  return words.charAt(0).toUpperCase() + words.slice(1)
}

const actionLabel = (t: TFunction, action: string) => t(`audit.actions.${action}`, { defaultValue: humanize(action) })
const fieldLabel = (t: TFunction, field: string) => t(`audit.fields.${field}`, { defaultValue: humanize(field) })

/** The precise kind of record (a charge, a stock receipt...), else its group. */
function entityLabel(t: TFunction, e: AuditEvent) {
  return t(`audit.entities.${e.entity}`, { defaultValue: t(`audit.types.${e.type}`, { defaultValue: humanize(e.entity) }) })
}

/** Number or name as recorded; a draft has no number yet; otherwise the kind of record. */
function recordLabel(t: TFunction, e: AuditEvent) {
  if (e.entity === 'export') {
    const report = e.changes.find((c) => c.field === 'report')?.after
    return [report && fieldValue(t, 'report', report), e.ref].filter(Boolean).join(' · ') || entityLabel(t, e)
  }
  if (e.ref) return e.ref
  return e.entity === 'purchase' || e.entity === 'sale' ? t('audit.draft') : entityLabel(t, e)
}

/** 65 ticks would bury the change: before lists only what was taken away and after only what was given. */
function ticksChanged(c: AuditChange): AuditChange {
  if (c.field !== 'permissions' || !c.before || !c.after) return c
  const [before, after] = [c.before.split(', '), c.after.split(', ')]
  return { ...c, before: before.filter((k) => !after.includes(k)).join(', '), after: after.filter((k) => !before.includes(k)).join(', ') }
}

/** "Purchases: See, Confirm; Stock: See" */
const ticksText = (t: TFunction, keys: string[]) => [...new Set(keys.map(areaOf))].map((area) =>
  `${t(`permissions.areas.${area}`, { defaultValue: humanize(area) })}: ${keys.filter((k) => areaOf(k) === area)
    .map((k) => t(`permissions.items.${k}`, { defaultValue: k })).join(', ')}`).join('; ')

const MONEY = new Set(['amount', 'grossAmount', 'netPayable', 'netReceivable', 'firmChargesTotal', 'farmerDeductionsTotal',
  'invoiceDeductionsTotal', 'costOfGoods', 'margin', 'value'])
const NUMBER = /^-?\d+(\.\d+)?$/

/** Values are stored as text: dates as ISO, amounts as plain numbers, choices as codes. Names are shown as recorded. */
function fieldValue(t: TFunction, field: string, value: string | null) {
  if (value === null || value === '') return '–'
  if (field === 'permissions') return ticksText(t, value.split(', '))
  if (field === 'status') return t(`audit.statusValues.${value}`, { defaultValue: humanize(value) })
  if (value === 'true' || value === 'false') return t(`audit.values.${value}`)
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return formatDate(value)
  if (/^\d{4}-\d{2}-\d{2}T/.test(value)) return formatDateTime(value)
  if (NUMBER.test(value)) {
    if (MONEY.has(field)) return formatRupees(value)
    if (field === 'rate' || field === 'costPerKg') return formatRate(value)
    if (field.endsWith('Kg')) return formatKg(value)
    return value
  }
  // Codes: PER_QTL, HI, cash, neft_rtgs. A known one is translated; any other lower-case word is shown as recorded.
  if (/^[A-Z][A-Z0-9_]*$/.test(value)) return t(`audit.values.${value.toLowerCase()}`, { defaultValue: humanize(value) })
  if (/^[a-z][a-z0-9]*(_[a-z0-9]+)*$/.test(value)) return t(`audit.values.${value}`, { defaultValue: value })
  return value
}
