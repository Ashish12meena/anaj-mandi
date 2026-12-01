import { useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { LockKeyhole, LockKeyholeOpen } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { formatDate } from '@/utils/format'
import { FINANCIAL_YEAR, TODAY } from '@/mocks/data'
import { deductionRequests, purchases } from '@/mocks/transactions'
import { sales } from '@/mocks/stock'
import { lockHistory } from '@/mocks/settings'

const FY_START = '2026-04-01'
const FY_END = '2027-03-31'

/**
 * Lock date and financial year - PRD 20.4. Locking protects figures already checked or given to
 * a CA, bank or partner. Moving the lock earlier (unlocking) needs a reason; every change is in
 * the audit log. A year can be closed only after it ends; open items are listed but do not block.
 */
export function LockDatePage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const current = firm.lockDate
  const [date, setDate] = useState(current ?? '')
  const [reason, setReason] = useState('')
  const [confirming, setConfirming] = useState(false)
  const [tried, setTried] = useState(false)
  const unlocking = Boolean(current && date && date < current)
  const errors = {
    date: !date ? t('lock.dateRequired') : date > TODAY ? t('lock.future') : date === current ? t('lock.same') : undefined,
    reason: unlocking && !reason.trim() ? t('lock.reasonRequired') : undefined,
  }

  const drafts = purchases.filter((p) => p.status === 'draft').length + sales.filter((s) => s.status === 'draft').length
  const pending = deductionRequests.filter((d) => d.status === 'pending').length
  const notReceived = purchases.filter((p) => p.status === 'confirmed' && p.stockStatus !== 'received').length
  const canClose = TODAY > FY_END

  return (
    <div className="space-y-6">
      <PageHeader title={t('lock.title')} description={t('lock.description')} />

      <div className="grid items-start gap-6 xl:grid-cols-2">
        <Panel>
          <PanelHeader title={t('lock.current')} />
          <PanelBody className="space-y-4">
            <p className="flex items-center gap-3 text-lg font-semibold text-ink">
              <LockKeyhole className="size-5 text-primary" aria-hidden="true" />
              {current ? t('shell.booksLocked', { date: formatDate(current) }) : t('lock.none')}
            </p>
            <p className="text-sm text-ink-secondary">{t('lock.meaning')}</p>
            <div className="grid gap-4 border-t border-line pt-4 sm:grid-cols-2">
              <Field label={t('lock.newDate')} error={tried ? errors.date : undefined} helper={t('lock.newDateHelper')}>
                <Input type="date" value={date} max={TODAY} onChange={(e) => setDate(e.target.value)} />
              </Field>
              {unlocking && (
                <Field label={t('lock.reason')} required error={tried ? errors.reason : undefined}>
                  <Input value={reason} onChange={(e) => setReason(e.target.value)} />
                </Field>
              )}
            </div>
            {unlocking && <p className="rounded-md bg-warning-subtle px-3 py-2 text-sm text-warning-ink">{t('lock.unlockWarning', { from: formatDate(date), to: formatDate(current!) })}</p>}
            <div className="flex justify-end">
              <Button variant={unlocking ? 'destructive' : 'primary'} onClick={() => { setTried(true); if (!errors.date && !errors.reason) setConfirming(true) }}>
                {unlocking ? <LockKeyholeOpen aria-hidden="true" /> : <LockKeyhole aria-hidden="true" />}{unlocking ? t('lock.unlock') : t('lock.lock')}
              </Button>
            </div>
          </PanelBody>
        </Panel>

        <Panel>
          <PanelHeader title={t('lock.closeYear', { fy: FINANCIAL_YEAR })} description={t('lock.yearRange', { from: formatDate(FY_START), to: formatDate(FY_END) })} />
          <PanelBody className="space-y-4">
            <p className="text-sm">{t('lock.closeMeaning', { date: formatDate(FY_END) })}</p>
            <div>
              <p className="mb-2 text-sm font-medium text-ink">{t('lock.openItems')}</p>
              <ul className="divide-y divide-line rounded-md border border-line text-sm">
                <OpenItem label={t('lock.items.drafts')} count={drafts} to="/purchases?status=draft" />
                <OpenItem label={t('lock.items.pending')} count={pending} to="/reports/deductions?status=pending" />
                <OpenItem label={t('lock.items.notReceived')} count={notReceived} to="/stock" />
              </ul>
              <p className="mt-2 text-xs text-ink-secondary">{t('lock.openItemsNote')}</p>
            </div>
            <div className="flex flex-wrap items-center justify-end gap-3">
              {!canClose && <span className="text-xs text-ink-secondary">{t('lock.closeAfter', { date: formatDate(FY_END) })}</span>}
              <Button variant="secondary" disabled={!canClose}>{t('lock.closeButton', { fy: FINANCIAL_YEAR })}</Button>
            </div>
          </PanelBody>
        </Panel>
      </div>

      <Panel>
        <PanelHeader title={t('lock.history')} />
        <Table>
          <THead><Tr><Th>{t('lock.columns.when')}</Th><Th>{t('lock.columns.user')}</Th><Th>{t('lock.columns.change')}</Th><Th>{t('lock.reason')}</Th></Tr></THead>
          <TBody>
            {lockHistory.map((h) => (
              <Tr key={h.at}>
                <Td className="whitespace-nowrap">{formatDate(h.at.slice(0, 10))} {h.at.slice(11, 16)}</Td>
                <Td>{h.user}</Td>
                <Td primary>{t('lock.changed', { from: h.from ? formatDate(h.from) : t('lock.notSet'), to: formatDate(h.to) })}</Td>
                <Td>{h.reason || '–'}</Td>
              </Tr>
            ))}
          </TBody>
        </Table>
      </Panel>

      <Dialog
        open={confirming}
        onOpenChange={setConfirming}
        title={unlocking ? t('lock.confirmUnlockTitle') : t('lock.confirmLockTitle', { date: date ? formatDate(date) : '' })}
        description={unlocking ? t('lock.confirmUnlockBody', { date: date ? formatDate(date) : '' }) : t('lock.confirmLockBody', { date: date ? formatDate(date) : '' })}
        footer={
          <>
            <Button variant="secondary" onClick={() => setConfirming(false)}>{t('common.cancel')}</Button>
            <Button variant={unlocking ? 'destructive' : 'primary'} onClick={() => { setConfirming(false); toast(t('common.notSaved')) }}>{unlocking ? t('lock.unlock') : t('lock.lock')}</Button>
          </>
        }
      />
    </div>
  )
}

function OpenItem({ label, count, to }: { label: string; count: number; to: string }) {
  return (
    <li className="flex items-center justify-between gap-3 px-3 py-2">
      <span>{label}</span>
      {count > 0 ? <Link to={to} className="font-semibold text-primary hover:underline">{count}</Link> : <span className="text-ink-secondary">0</span>}
    </li>
  )
}
