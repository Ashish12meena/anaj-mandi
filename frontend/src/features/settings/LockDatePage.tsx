import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2, LockKeyhole, LockKeyholeOpen } from 'lucide-react'
import { toast } from 'sonner'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatDateTime } from '@/utils/format'
import { lockApi, useLockStatus, type FinancialYear, type LockChange, type LockStatus } from './lock'

/**
 * Lock date and financial year - PRD 20.4. Locking protects figures already checked or given to
 * a CA, bank or partner. Moving the lock earlier or removing it (unlocking) needs a reason; every
 * change is in the history and the audit log. A year can be closed only after it ends; its open
 * items are listed but do not block. Staff see the lock but only an owner changes it.
 */
export function LockDatePage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const status = useLockStatus(firm.id)

  return (
    <div className="space-y-6">
      <PageHeader title={t('lock.title')} description={t('lock.description')} />
      {status.isPending ? (
        <div className="flex justify-center py-16" role="status">
          <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
        </div>
      ) : status.isError ? (
        <Panel>
          <div className="space-y-3 px-5 py-6">
            <p className="text-sm text-danger" role="alert">{errorText(t, status.error)}</p>
            <Button variant="secondary" size="sm" onClick={() => void status.refetch()}>{t('mandis.retry')}</Button>
          </div>
        </Panel>
      ) : (
        <>
          <div className="grid items-start gap-6 xl:grid-cols-2">
            {/* Keyed on the lock date: a saved change (here or by another owner) starts the form afresh. */}
            <LockPanel key={status.data.lockDate ?? 'none'} firmId={firm.id} status={status.data} />
            <YearPanel firmId={firm.id} status={status.data} />
          </div>
          <HistoryPanel history={status.data.history} />
        </>
      )}
    </div>
  )
}

function LockPanel({ firmId, status }: { firmId: string; status: LockStatus }) {
  const { t } = useTranslation()
  const current = status.lockDate
  const canChange = useFirm().can('settings.lock')
  const [date, setDate] = useState(current ?? '')
  const [reason, setReason] = useState('')
  const [tried, setTried] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const next = date || null
  const unlocking = Boolean(current && (!next || next < current))
  const errors = {
    date: !next && !current ? t('lock.dateRequired') : next && next > status.today ? t('lock.future') : next === current ? t('lock.same') : undefined,
    reason: unlocking && !reason.trim() ? t('lock.reasonRequired') : undefined,
  }

  async function save() {
    setSaving(true)
    setError(null)
    try {
      const saved = await lockApi.setLockDate(firmId, next, reason)
      setConfirming(false)
      toast.success(saved.lockDate ? t('lock.done.locked', { date: formatDate(saved.lockDate) }) : t('lock.done.removed'))
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Panel>
      <PanelHeader title={t('lock.current')} />
      <PanelBody className="space-y-4">
        <p className="flex items-center gap-3 text-lg font-semibold text-ink">
          <LockKeyhole className="size-5 text-primary" aria-hidden="true" />
          {current ? t('shell.booksLocked', { date: formatDate(current) }) : t('lock.none')}
        </p>
        <p className="text-sm text-ink-secondary">{t('lock.meaning')}</p>
        {!canChange ? (
          <p className="border-t border-line pt-4 text-sm text-ink-secondary">{t('lock.askOwner')}</p>
        ) : (
          <>
            <div className="grid gap-4 border-t border-line pt-4 sm:grid-cols-2">
              <Field label={t('lock.newDate')} error={tried ? errors.date : undefined} helper={t('lock.newDateHelper')}>
                <Input type="date" value={date} max={status.today} onChange={(e) => setDate(e.target.value)} />
              </Field>
              {unlocking && (
                <Field label={t('lock.reason')} required error={tried ? errors.reason : undefined}>
                  <Input value={reason} maxLength={500} onChange={(e) => setReason(e.target.value)} />
                </Field>
              )}
            </div>
            {unlocking && (
              <p className="rounded-md bg-warning-subtle px-3 py-2 text-sm text-warning-ink">
                {next
                  ? t('lock.unlockWarning', { from: formatDate(next), to: formatDate(current!) })
                  : t('lock.removeWarning', { to: formatDate(current!) })}
              </p>
            )}
            <div className="flex justify-end">
              <Button variant={unlocking ? 'destructive' : 'primary'}
                onClick={() => { setTried(true); setError(null); if (!errors.date && !errors.reason) setConfirming(true) }}>
                {unlocking ? <LockKeyholeOpen aria-hidden="true" /> : <LockKeyhole aria-hidden="true" />}{unlocking ? t('lock.unlock') : t('lock.lock')}
              </Button>
            </div>
          </>
        )}
      </PanelBody>

      <Dialog
        open={confirming}
        onOpenChange={(open) => { if (!saving) setConfirming(open) }}
        title={unlocking ? t('lock.confirmUnlockTitle') : t('lock.confirmLockTitle', { date: next ? formatDate(next) : '' })}
        description={unlocking
          ? (next ? t('lock.confirmUnlockBody', { date: formatDate(next) }) : t('lock.confirmRemoveBody'))
          : t('lock.confirmLockBody', { date: next ? formatDate(next) : '' })}
        footer={
          <>
            <Button variant="secondary" disabled={saving} onClick={() => setConfirming(false)}>{t('common.cancel')}</Button>
            <Button variant={unlocking ? 'destructive' : 'primary'} disabled={saving} onClick={() => void save()}>
              {saving && <Loader2 className="animate-spin" aria-hidden="true" />}{unlocking ? t('lock.unlock') : t('lock.lock')}
            </Button>
          </>
        }
      >
        {error && <p className="text-sm text-danger" role="alert">{error}</p>}
      </Dialog>
    </Panel>
  )
}

/** The oldest ended year still open; if every ended year is closed, the current year (not closable yet). */
function yearToClose(years: FinancialYear[]): FinancialYear {
  return years.find((y) => y.ended && !y.closed) ?? years[years.length - 1]
}

function YearPanel({ firmId, status }: { firmId: string; status: LockStatus }) {
  const { t } = useTranslation()
  const year = yearToClose(status.years)
  const closedYears = status.years.filter((y) => y.closed).reverse()
  const canChange = useFirm().can('settings.lock')
  const [confirming, setConfirming] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const { drafts, pendingDeductions, awaitingStock } = year.openItems

  async function close() {
    setSaving(true)
    setError(null)
    try {
      const saved = await lockApi.closeYear(firmId, year.financialYear)
      setConfirming(false)
      toast.success(t('lock.done.closed', { fy: year.financialYear, date: formatDate(saved.lockDate!) }))
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Panel>
      <PanelHeader title={t('lock.closeYear', { fy: year.financialYear })}
        description={t('lock.yearRange', { from: formatDate(year.from), to: formatDate(year.to) })} />
      <PanelBody className="space-y-4">
        {year.closed ? (
          <p className="text-sm">{t('lock.allClosed')}</p>
        ) : (
          <>
            <p className="text-sm">{t('lock.closeMeaning', { date: formatDate(year.to) })}</p>
            <div>
              <p className="mb-2 text-sm font-medium text-ink">{t('lock.openItems')}</p>
              <ul className="divide-y divide-line rounded-md border border-line text-sm">
                <OpenItem label={t('lock.items.drafts')} count={drafts} to="/purchases?status=draft" />
                <OpenItem label={t('lock.items.pending')} count={pendingDeductions} to="/reports/deductions?status=pending" />
                <OpenItem label={t('lock.items.notReceived')} count={awaitingStock} to="/stock" />
              </ul>
              <p className="mt-2 text-xs text-ink-secondary">{t('lock.openItemsNote')}</p>
            </div>
            {canChange ? (
              <div className="flex flex-wrap items-center justify-end gap-3">
                {!year.ended && <span className="text-xs text-ink-secondary">{t('lock.closeAfter', { date: formatDate(year.to) })}</span>}
                <Button variant="secondary" disabled={!year.ended} onClick={() => { setError(null); setConfirming(true) }}>
                  {t('lock.closeButton', { fy: year.financialYear })}
                </Button>
              </div>
            ) : (
              <p className="text-sm text-ink-secondary">{t('lock.askOwner')}</p>
            )}
          </>
        )}

        {closedYears.length > 0 && (
          <div className="border-t border-line pt-4">
            <p className="mb-2 text-sm font-medium text-ink">{t('lock.closedYears')}</p>
            <ul className="space-y-1.5 text-sm">
              {closedYears.map((y) => (
                <li key={y.financialYear} className="flex flex-wrap items-center gap-2">
                  <Badge tone="success">{t('lock.closed')}</Badge>
                  <span>{t('lock.closedOn', { fy: y.financialYear, date: y.closedAt ? formatDateTime(y.closedAt) : '–', user: y.closedBy ?? '–' })}</span>
                  {y.changedAfterClose && <Badge tone="warning">{t('lock.changedAfterClose')}</Badge>}
                </li>
              ))}
            </ul>
          </div>
        )}
      </PanelBody>

      <Dialog
        open={confirming}
        onOpenChange={(open) => { if (!saving) setConfirming(open) }}
        title={t('lock.confirmCloseTitle', { fy: year.financialYear })}
        description={t('lock.confirmCloseBody', { date: formatDate(year.to) })}
        footer={
          <>
            <Button variant="secondary" disabled={saving} onClick={() => setConfirming(false)}>{t('common.cancel')}</Button>
            <Button disabled={saving} onClick={() => void close()}>
              {saving && <Loader2 className="animate-spin" aria-hidden="true" />}{t('lock.closeButton', { fy: year.financialYear })}
            </Button>
          </>
        }
      >
        {error && <p className="text-sm text-danger" role="alert">{error}</p>}
      </Dialog>
    </Panel>
  )
}

function OpenItem({ label, count, to }: { label: string; count: number; to: string }) {
  return (
    <li className="flex items-center justify-between gap-3 px-3 py-2">
      <span>{label}</span>
      {count > 0 ? <RecordLink to={to} className="font-semibold text-primary hover:underline">{count}</RecordLink> : <span className="text-ink-secondary">0</span>}
    </li>
  )
}

function HistoryPanel({ history }: { history: LockChange[] }) {
  const { t } = useTranslation()
  const date = (d: string | null) => (d ? formatDate(d) : t('lock.notSet'))
  return (
    <Panel>
      <PanelHeader title={t('lock.history')} />
      {history.length === 0 ? (
        <p className="px-5 py-6 text-sm text-ink-secondary">{t('lock.noHistory')}</p>
      ) : (
        <Table>
          <THead><Tr><Th>{t('lock.columns.when')}</Th><Th>{t('lock.columns.user')}</Th><Th>{t('lock.columns.change')}</Th><Th>{t('lock.reason')}</Th></Tr></THead>
          <TBody>
            {history.map((h) => (
              <Tr key={`${h.at}-${h.type}`}>
                <Td className="whitespace-nowrap">{formatDateTime(h.at)}</Td>
                <Td>{h.user || '–'}</Td>
                <Td primary>
                  <span className="mr-2 font-medium">{t(`lock.types.${h.type}`, { fy: h.financialYear ?? '' })}</span>
                  {t('lock.changed', { from: date(h.from), to: date(h.to) })}
                </Td>
                <Td>{h.reason || '–'}</Td>
              </Tr>
            ))}
          </TBody>
        </Table>
      )}
    </Panel>
  )
}
