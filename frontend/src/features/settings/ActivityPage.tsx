import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { History, UsersRound, X } from 'lucide-react'
import { ListSkeleton } from '@/components/feedback/Skeleton'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatDateTime, formatRupees } from '@/utils/format'
import { businessToday } from '@/features/purchases/purchases'
import { ExportMenu } from '@/features/export/ExportMenu'
import { ACTIVITY_COLUMNS, activityGrid, entriesOf, entriesPath, periods, useActivity, type Period } from './activity'

/**
 * Settings -> Activity (docs/permissions-plan.md): what each person did in a period. Every number opens
 * the audit log with exactly the entries behind it. Seen by whoever may see the audit log.
 */
export function ActivityPage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const today = businessToday()
  const quick = periods(today)
  const from = params.get('from') || quick.month.from
  const to = params.get('to') || today
  const person = params.get('user') ?? ''
  const change = (values: Record<string, string>) => {
    const next = new URLSearchParams(params)
    for (const [key, value] of Object.entries(values)) if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }
  const same = (p: Period) => p.from === from && p.to === to

  const q = useActivity(firm.id, from, to)
  const people = (q.data ?? []).filter((p) => !person || p.memberId === person || (!USE_BACKEND && p.name.startsWith(person)))

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('activity.title')}
        description={t('activity.description')}
        actions={
          <>
            <ActionLink to="/settings/audit-log" className={buttonVariants({ variant: 'ghost' })}><History aria-hidden="true" />{t('nav.auditLog')}</ActionLink>
            <ExportMenu report="ACTIVITY" title={t('activity.title')} from={from} to={to} name={person ? people[0]?.name : undefined}
              disabled={people.length === 0 || q.isPlaceholderData} load={() => activityGrid(t, people)} />
          </>
        }
      />
      <Panel>
        <div className="flex flex-wrap items-end gap-3 border-b border-line p-4">
          <div className="flex flex-wrap gap-2" role="group" aria-label={t('activity.period')}>
            {(['today', 'week', 'month'] as const).map((k) => (
              <Button key={k} variant={same(quick[k]) ? 'primary' : 'secondary'} aria-pressed={same(quick[k])} onClick={() => change(quick[k])}>
                {t(`activity.periods.${k}`)}
              </Button>
            ))}
          </div>
          <Field label={t('common.from')} className="w-44"><Input type="date" value={from} max={to} onChange={(e) => change({ from: e.target.value })} className="h-9" /></Field>
          <Field label={t('common.to')} className="w-44"><Input type="date" value={to} min={from} max={today} onChange={(e) => change({ to: e.target.value })} className="h-9" /></Field>
          {person && <Button variant="ghost" onClick={() => change({ user: '' })}><X aria-hidden="true" />{t('activity.everyone')}</Button>}
        </div>

        {q.isError ? (
          <p className="px-4 py-6 text-sm text-danger" role="alert">{errorText(t, q.error)}</p>
        ) : q.isPending ? (
          <ListSkeleton />
        ) : people.length === 0 ? (
          <EmptyState icon={UsersRound} message={t('activity.empty')} />
        ) : (
          <Table>
            <THead><Tr>
              <Th>{t('activity.columns.person')}</Th>
              {ACTIVITY_COLUMNS.map((c) => <Th key={c.key}>{t(`activity.columns.${c.key}`)}</Th>)}
            </Tr></THead>
            <TBody>
              {people.map((p) => {
                const total = entriesOf(p)
                return (
                  <Tr key={p.memberId} className="align-top">
                    <Td primary>
                      {/* A plain span: on phones a div or .block directly in a cell is right-aligned (styles/index.css). */}
                      <span>
                      <span className="font-medium">{p.name}</span>
                      <Badge tone={p.role === 'owner' ? 'primary' : 'neutral'} className="ml-2">{t(`shell.roles.${p.role}`)}</Badge>
                      {!p.active && <Badge tone="neutral" className="ml-2">{t('users.status.deactivated')}</Badge>}
                      <span className="block text-sm">
                        {total === 0 ? <span className="text-ink-secondary">{t('activity.nothing')}</span>
                          : <RecordLink to={entriesPath(p.memberId, { from, to })} className="text-primary hover:underline">{t('activity.entryCount', { count: total })}</RecordLink>}
                      </span>
                      {p.latestEntry && <span className="block text-xs text-ink-secondary">{t('activity.latestEntry')}: {formatDateTime(p.latestEntry)}</span>}
                      </span>
                    </Td>
                    {ACTIVITY_COLUMNS.map((c) => {
                      const done = c.kinds.flatMap((kind) => { const n = p.counts[kind]; return n ? [{ kind, ...n }] : [] })
                      return (
                        <Td key={c.key}>
                          {done.length === 0 ? <span className="text-ink-secondary">–</span> : (
                            <span className="block space-y-1">
                              {done.map(({ kind, count, value }) => (
                                <span key={kind} className="block">
                                  <RecordLink to={entriesPath(p.memberId, { from, to }, kind)} className="text-primary hover:underline">
                                    <span className="tabular font-semibold">{count}</span> {t(`activity.short.${kind}`, { count })}
                                  </RecordLink>
                                  {value && <span className="tabular block text-xs text-ink-secondary">{formatRupees(value)}</span>}
                                </span>
                              ))}
                            </span>
                          )}
                        </Td>
                      )
                    })}
                  </Tr>
                )
              })}
            </TBody>
          </Table>
        )}
        <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('activity.note')}</p>
      </Panel>
    </div>
  )
}
