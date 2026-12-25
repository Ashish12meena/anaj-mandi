import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Check, MoreHorizontal, X, XCircle } from 'lucide-react'
import Decimal from 'decimal.js'
import { toast } from 'sonner'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { businessToday } from '@/features/purchases/purchases'
import { deductionsApi, firstOpenDate, requestDateLocked, type Deduction, type DeductionStatus } from '../deductions'

const AMOUNT = /^\d+(\.\d{1,2})?$/

export function DeductionStatusBadge({ status }: { status: DeductionStatus }) {
  const { t } = useTranslation()
  const tone = status === 'pending' ? 'warning' : status === 'approved' ? 'success' : 'neutral'
  return <Badge tone={tone}>{t(`farmerDetail.deductionStatus.${status}`)}</Badge>
}

/**
 * Deductions with their decisions; approving or rejecting a pending one, and cancelling an approved
 * one, each need their own permission (PRD 12.6). `showFarmer` for the register, `showPurchase` everywhere but a purchase's own page.
 */
export function DeductionsTable({ rows, showFarmer, showPurchase = true }: { rows: Deduction[]; showFarmer?: boolean; showPurchase?: boolean }) {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const [deciding, setDeciding] = useState<{ d: Deduction; approve: boolean } | null>(null)
  const [cancelling, setCancelling] = useState<Deduction | null>(null)
  const [cancelKey, setCancelKey] = useState(newActionKey)

  async function cancel(d: Deduction, reason: string) {
    await deductionsApi.cancel(firm.id, d.id, reason, cancelKey)
    toast.success(t('deductions.cancelled'))
  }

  return (
    <>
      <Table>
        <THead>
          <Tr>
            <Th>{t('deductions.columns.date')}</Th>
            {showFarmer && <Th>{t('deductions.columns.farmer')}</Th>}
            {showPurchase && <Th>{t('deductions.columns.purchase')}</Th>}
            <Th>{t('deductions.columns.reason')}</Th>
            <Th>{t('deductions.columns.requestedBy')}</Th>
            <Th>{t('deductions.columns.status')}</Th>
            <Th numeric>{t('deductions.columns.amount')}</Th>
            <Th><span className="sr-only">{t('common.actions')}</span></Th>
          </Tr>
        </THead>
        <TBody>
          {rows.map((d) => {
            const off = d.status === 'rejected' || d.status === 'cancelled'
            return (
              <Tr key={d.id} className={cn(off && 'text-ink-secondary')}>
                <Td className="whitespace-nowrap">{formatDate(d.date)}</Td>
                {showFarmer && (
                  <Td primary className="whitespace-nowrap">
                    {d.farmer ? <RecordLink to={`/farmers/${d.farmer.id}?tab=deductions`} className="font-medium text-primary hover:underline">{d.farmer.name}</RecordLink> : '–'}
                    {d.farmer?.village && <span className="block text-xs text-ink-secondary">{d.farmer.village}</span>}
                  </Td>
                )}
                {showPurchase && (
                  <Td className="whitespace-nowrap">
                    {d.purchase ? <RecordLink to={`/purchases/${d.purchase.id}`} className="text-primary hover:underline">{d.purchase.number}</RecordLink> : '–'}
                  </Td>
                )}
                <Td primary={!showFarmer}>
                  <span className="block max-w-80">{d.reason}</span>
                  {d.note && <span className="block max-w-80 text-xs text-ink-secondary">{t('deductions.noteBy', { note: d.note, name: d.decidedBy })}</span>}
                  {d.cancelReason && <span className="block max-w-80 text-xs text-ink-secondary">{t('deductions.cancelledBecause', { reason: d.cancelReason })}</span>}
                </Td>
                <Td className="whitespace-nowrap">{d.requestedBy || '–'}</Td>
                <Td className="whitespace-nowrap">
                  <DeductionStatusBadge status={d.status} />
                  {d.status === 'approved' && d.effectiveDate && d.effectiveDate !== d.date && (
                    <span className="block text-xs text-ink-secondary">{t('deductions.postedOn', { date: formatDate(d.effectiveDate) })}</span>
                  )}
                  {d.decidedBy && !d.note && d.status !== 'pending' && (
                    <span className="block text-xs text-ink-secondary">{t('deductions.by', { name: d.decidedBy })}</span>
                  )}
                </Td>
                <Td numeric className={cn('font-semibold', off && 'line-through')}>{formatRupees(d.amount)}</Td>
                <Td className="whitespace-nowrap text-right">
                  {can('deduction.approve') && d.status === 'pending' && (
                    <span className="inline-flex gap-1">
                      <Button size="sm" variant="secondary" onClick={() => setDeciding({ d, approve: true })}>
                        <Check aria-hidden="true" />{t('farmerDetail.approve')}
                      </Button>
                      <Button size="sm" variant="ghost" onClick={() => setDeciding({ d, approve: false })}>
                        <X aria-hidden="true" />{t('farmerDetail.reject')}
                      </Button>
                    </span>
                  )}
                  {can('deduction.cancel') && d.status === 'approved' && (
                    <DropdownMenu>
                      <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${d.reason}`}>
                        <MoreHorizontal className="size-4" aria-hidden="true" />
                      </DropdownMenuTrigger>
                      <DropdownMenuContent>
                        <DropdownMenuItem onSelect={() => { setCancelKey(newActionKey()); setCancelling(d) }}>
                          <XCircle aria-hidden="true" />{t('deductions.cancelAction')}
                        </DropdownMenuItem>
                      </DropdownMenuContent>
                    </DropdownMenu>
                  )}
                </Td>
              </Tr>
            )
          })}
        </TBody>
      </Table>

      {deciding && <DecideDeductionDialog key={deciding.d.id} deduction={deciding.d} approve={deciding.approve} onClose={() => setDeciding(null)} />}
      <CancelRecordDialog
        open={cancelling !== null}
        onClose={() => setCancelling(null)}
        title={t('deductions.cancelTitle', { amount: cancelling ? formatRupees(cancelling.amount) : '' })}
        description={cancelling ? t('deductions.cancelBody', { amount: formatRupees(cancelling.amount), farmer: cancelling.farmer?.name ?? '' }) : ''}
        confirmLabel={t('deductions.cancelAction')}
        onConfirm={cancelling && USE_BACKEND ? (reason) => cancel(cancelling, reason) : undefined}
      />
    </>
  )
}

/**
 * The owner's decision on a pending request. Approving posts it on its request date; when that date is
 * locked, on an open date the owner chooses, not before the request (PRD 12.6).
 */
function DecideDeductionDialog({ deduction: d, approve, onClose }: { deduction: Deduction; approve: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const today = businessToday()
  const locked = approve && requestDateLocked(d, firm.lockDate)
  const firstOpen = firstOpenDate(d, firm.lockDate, today)
  const [date, setDate] = useState(firstOpen ?? '')
  const [note, setNote] = useState('')
  const [saving, setSaving] = useState(false)
  const [key] = useState(newActionKey)
  const dateError = !locked ? undefined : !firstOpen ? t('deductions.noOpenDate')
    : !date ? t('money.required') : date > today ? t('money.dateFuture')
      : date < firstOpen ? t('deductions.effectiveLocked', { date: formatDate(firstOpen) }) : undefined

  async function save() {
    if (dateError) return
    if (!USE_BACKEND) { onClose(); toast(t('common.notSaved')); return }
    setSaving(true)
    try {
      if (approve) {
        await deductionsApi.approve(firm.id, d.id, locked ? date : null, note, key)
        toast.success(t('deductions.approved', { amount: formatRupees(d.amount) }))
      } else {
        await deductionsApi.reject(firm.id, d.id, note, key)
        toast.success(t('deductions.rejected'))
      }
      onClose()
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  const amount = formatRupees(d.amount)
  return (
    <Dialog
      open
      onOpenChange={(o) => !o && !saving && onClose()}
      title={t(approve ? 'deductions.approveTitle' : 'deductions.rejectTitle', { amount })}
      description={approve
        ? t(d.purchase ? 'deductions.approveBodyBill' : 'deductions.approveBody', { amount, farmer: d.farmer?.name ?? '', bill: d.purchase?.number ?? '' })
        : t('deductions.rejectBody')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('common.cancel')}</Button>
          <Button variant={approve ? 'primary' : 'destructive'} disabled={saving || Boolean(dateError)} onClick={() => void save()}>
            {saving ? t('common.saving') : t(approve ? 'farmerDetail.approve' : 'farmerDetail.reject')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        <div className="rounded-md bg-surface-muted p-3 text-sm">
          <p className="font-medium text-ink">{d.reason}</p>
          <p className="text-ink-secondary">
            {formatDate(d.date)}{d.requestedBy ? ` · ${t('deductions.by', { name: d.requestedBy })}` : ''}
          </p>
        </div>
        {locked && (
          <Field label={t('deductions.fields.effectiveDate')} required error={dateError}
            helper={t('deductions.lockedDate', { date: formatDate(d.date) })}>
            <Input type="date" value={date} min={firstOpen ?? undefined} max={today} disabled={!firstOpen} onChange={(e) => setDate(e.target.value)} />
          </Field>
        )}
        <Field label={t('deductions.fields.note')}>
          <Input value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} />
        </Field>
      </div>
    </Dialog>
  )
}

export type DeductionBill = { id: string; label: string; outstanding: Decimal }

/**
 * PRD 12.4-12.5: any member asks; nothing changes until the owner approves. A deduction on a purchase
 * settles part of that bill and cannot be more than it still owes; without one it only lowers the balance.
 */
export function RequestDeductionDialog({ open, onOpenChange, farmer, bills, purchaseId: fixedPurchase }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  farmer: { id: string; name: string }
  /** The farmer's confirmed purchases that still owe something. */
  bills: DeductionBill[]
  /** From a purchase's page: that purchase, not changeable. */
  purchaseId?: string
}) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const today = businessToday()
  const [v, setV] = useState({ date: today, purchaseId: fixedPurchase ?? '', amount: '', reason: '' })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [key, setKey] = useState(newActionKey)
  const bill = bills.find((b) => b.id === v.purchaseId)
  const amountOk = AMOUNT.test(v.amount.trim()) && Number(v.amount) > 0
  const errors = {
    date: !v.date ? t('money.required') : v.date > today ? t('money.dateFuture')
      : firm.lockDate && v.date <= firm.lockDate ? t('deductions.dateLocked') : undefined,
    amount: !amountOk ? t('newPurchase.charges.overrideAmountInvalid')
      : bill && new Decimal(v.amount).gt(bill.outstanding) ? t('deductions.moreThanDue', { amount: formatRupees(bill.outstanding) }) : undefined,
    reason: !v.reason.trim() ? t('farmerDetail.reasonRequired') : undefined,
  }
  const close = () => {
    setV({ date: today, purchaseId: fixedPurchase ?? '', amount: '', reason: '' })
    setTried(false)
    setKey(newActionKey())
    onOpenChange(false)
  }

  async function save() {
    setTried(true)
    if (errors.date || errors.amount || errors.reason) return
    if (!USE_BACKEND) { close(); toast(t('common.notSaved')); return }
    setSaving(true)
    try {
      await deductionsApi.request(firm.id, { farmerId: farmer.id, date: v.date, amount: v.amount, reason: v.reason, purchaseId: v.purchaseId }, key)
      toast.success(t('deductions.requested', { amount: formatRupees(v.amount.trim()) }))
      close()
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && !saving && close()}
      title={t('farmerDetail.requestDeduction')}
      description={t('deductions.requestBody', { farmer: farmer.name })}
      footer={
        <>
          <Button variant="secondary" onClick={close} disabled={saving}>{t('common.cancel')}</Button>
          <Button disabled={saving} onClick={() => void save()}>{saving ? t('common.saving') : t('deductions.send')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('deductions.fields.date')} required error={tried ? errors.date : undefined}>
          <Input type="date" value={v.date} max={today} onChange={(e) => setV((s) => ({ ...s, date: e.target.value }))} />
        </Field>
        <Field label={t('deductions.fields.amount')} required error={tried ? errors.amount : undefined}>
          <Input value={v.amount} onChange={(e) => setV((s) => ({ ...s, amount: e.target.value }))} inputMode="decimal" unit="₹" autoFocus />
        </Field>
        <Field label={t('deductions.fields.purchase')} className="sm:col-span-2"
          helper={bill ? t('deductions.billHelper', { amount: formatRupees(bill.outstanding) }) : t('deductions.noBillHelper')}>
          <Select value={v.purchaseId} disabled={Boolean(fixedPurchase)} onChange={(e) => setV((s) => ({ ...s, purchaseId: e.target.value }))}>
            <option value="">{t('deductions.noBill')}</option>
            {bills.map((b) => <option key={b.id} value={b.id}>{b.label}</option>)}
          </Select>
        </Field>
        <Field label={t('deductions.fields.reason')} required error={tried ? errors.reason : undefined} className="sm:col-span-2">
          <Input value={v.reason} maxLength={500} onChange={(e) => setV((s) => ({ ...s, reason: e.target.value }))} />
        </Field>
        <p className="text-xs text-ink-secondary sm:col-span-2">{t('deductions.waitsForOwner')}</p>
      </div>
    </Dialog>
  )
}
