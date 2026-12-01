import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Eye, History } from 'lucide-react'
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
import { formatDate } from '@/utils/format'
import { auditEvents, auditUsers, type AuditAction, type AuditEvent, type AuditRecordType } from '@/mocks/audit'

const TYPES: AuditRecordType[] = ['purchase', 'sale', 'farmer_payment', 'client_receipt', 'deduction', 'opening_balance', 'settings', 'user', 'lock', 'bill']
const ACTIONS: AuditAction[] = ['created', 'confirmed', 'recorded', 'approved', 'cancelled', 'changed', 'locked', 'deactivated', 'printed']
const TONE: Partial<Record<AuditAction, BadgeTone>> = { cancelled: 'danger-outline', approved: 'success', confirmed: 'primary', locked: 'warning', deactivated: 'warning' }
const FILTER_KEYS = ['from', 'to', 'user', 'type', 'action'] as const
const PAGE_SIZE = 15
const when = (iso: string) => `${formatDate(iso.slice(0, 10))} ${iso.slice(11, 16)}`

/** Audit log - guideline 8.22, PRD 20.1. Read-only: nothing here can be edited or deleted. */
export function AuditLogPage() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const [open, setOpen] = useState<AuditEvent | null>(null)
  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }
  const page = Math.max(1, Number(params.get('page') ?? 1))
  const goPage = (n: number) => { const next = new URLSearchParams(params); next.set('page', String(n)); setParams(next, { replace: true }) }
  const query = params.toString()
  const rows = useMemo(() => auditEvents.filter((e) => (!f.from || e.at.slice(0, 10) >= f.from) && (!f.to || e.at.slice(0, 10) <= f.to)
    && (!f.user || e.user === f.user) && (!f.type || e.recordType === f.type) && (!f.action || e.action === f.action)), [query]) // eslint-disable-line react-hooks/exhaustive-deps -- f is derived from query
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const pages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE))
  const shown = rows.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  return (
    <div className="space-y-6">
      <PageHeader title={t('audit.title')} description={t('audit.description')} />
      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-5" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <Field label={t('audit.columns.user')}>
            <Select value={f.user} onChange={(e) => set('user', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>{auditUsers.map((u) => <option key={u} value={u}>{u}</option>)}
            </Select>
          </Field>
          <Field label={t('audit.columns.type')}>
            <Select value={f.type} onChange={(e) => set('type', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>{TYPES.map((x) => <option key={x} value={x}>{t(`audit.types.${x}`)}</option>)}
            </Select>
          </Field>
          <Field label={t('audit.columns.action')}>
            <Select value={f.action} onChange={(e) => set('action', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>{ACTIONS.map((x) => <option key={x} value={x}>{t(`audit.actions.${x}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {rows.length === 0 ? (
          <EmptyState icon={History} message={t('audit.noResults')}
            action={anyFilter && <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>} />
        ) : (
          <Table>
            <THead><Tr>
              <Th>{t('audit.columns.when')}</Th><Th>{t('audit.columns.user')}</Th><Th>{t('audit.columns.action')}</Th><Th>{t('audit.columns.type')}</Th>
              <Th>{t('audit.columns.record')}</Th><Th optional>{t('audit.columns.reason')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
            </Tr></THead>
            <TBody>
              {shown.map((e) => (
                <Tr key={e.id}>
                  <Td className="tabular whitespace-nowrap">{when(e.at)}</Td>
                  <Td className="whitespace-nowrap">{e.user}</Td>
                  <Td><Badge tone={TONE[e.action] ?? 'neutral'}>{t(`audit.actions.${e.action}`)}</Badge></Td>
                  <Td className="whitespace-nowrap">{t(`audit.types.${e.recordType}`)}</Td>
                  <Td primary>{e.ref}{e.party && <span className="block text-xs text-ink-secondary">{e.party}</span>}</Td>
                  <Td optional className="max-w-64 text-ink-secondary">{e.reason ?? ''}</Td>
                  <Td actions className="text-right">
                    <Button size="sm" variant="ghost" onClick={() => setOpen(e)} aria-label={`${t('audit.details')} ${e.ref}`}><Eye aria-hidden="true" />{t('audit.details')}</Button>
                  </Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
          <span>{t('audit.readOnly')} · {t('common.pageInfo', { page, pages, total: rows.length })}</span>
          <span className="flex gap-2">
            <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
            <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
          </span>
        </div>
      </Panel>

      <Dialog
        open={open !== null}
        onOpenChange={(o) => !o && setOpen(null)}
        title={open ? `${t(`audit.actions.${open.action}`)} · ${t(`audit.types.${open.recordType}`)}` : ''}
        description={open ? t('audit.by', { user: open.user, when: when(open.at) }) : ''}
        footer={open?.to && <Link to={open.to} className={buttonVariants({ variant: 'secondary' })}>{t('audit.openRecord')}</Link>}
      >
        {open && (
          <div className="space-y-4 text-sm">
            <p><span className="text-ink-secondary">{t('audit.columns.record')}: </span><strong>{open.ref}</strong>{open.party && ` · ${open.party}`}</p>
            {open.changes && open.changes.length > 0 && (
              <table className="w-full">
                <thead><tr className="text-left text-xs text-ink-secondary"><th className="py-1">{t('audit.field')}</th><th>{t('audit.old')}</th><th>{t('audit.new')}</th></tr></thead>
                <tbody className="divide-y divide-line">
                  {open.changes.map((c) => (
                    <tr key={c.field}>
                      <td className="py-2 font-medium">{t(`audit.fields.${c.field}`)}</td>
                      <td className="text-ink-secondary">{fieldValue(c.field, c.old, t) || '–'}</td>
                      <td>{fieldValue(c.field, c.new, t)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
            {open.reason && <p><span className="text-ink-secondary">{t('audit.columns.reason')}: </span>{open.reason}</p>}
          </div>
        )}
      </Dialog>
    </div>
  )
}

/** Status values are stored as keys; dates as ISO. Everything else is shown as recorded. */
function fieldValue(field: string, value: string, t: (k: string) => string) {
  if (field === 'status' && value) return t(`audit.statusValues.${value}`)
  if (field === 'lockDate' && /^\d{4}-\d{2}-\d{2}$/.test(value)) return formatDate(value)
  if (field === 'access' && value) return t(`users.status.${value}`)
  return value
}
