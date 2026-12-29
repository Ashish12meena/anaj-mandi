import { useState, type ReactNode } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Ban, FileText, HandCoins, MinusCircle, PackageCheck, Pencil, Printer } from 'lucide-react'
import { toast } from 'sonner'
import { ListSkeleton, RecordSkeleton } from '@/components/feedback/Skeleton'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { DocumentStatusBadge, PaymentStatusBadge, StockStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useLanguageTexts } from '@/i18n/useLanguageTexts'
import { useFirm } from '@/app/providers/FirmProvider'
import { USE_BACKEND } from '@/app/config'
import { formatDate, formatDateTime, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { errorText } from '@/services/api/errorText'
import { newActionKey } from '@/services/api/client'
import { NO_DEDUCTION_FILTERS, useDeductions } from '@/features/deductions/deductions'
import { DeductionStatusBadge, RequestDeductionDialog } from '@/features/deductions/components/DeductionParts'
import { PurchaseBill } from './components/PurchaseBill'
import { payBillPath } from '@/features/payments/partyMoney'
import { CancelPurchaseDialog } from './components/CancelPurchaseDialog'
import { PurchaseDetailsDialog } from './components/PurchaseDetailsDialog'
import { ReceiveStockDialog } from './components/ReceiveStockDialog'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { purchasesApi, usePurchase, type PurchaseDetailsInput, type PurchaseRecord, type ReceiveInput, type StockReceipt } from './purchases'

/**
 * Purchase detail with bill preview - guideline 8.23, PRD 10.1-10.3.
 * The bill can be printed in English or Hindi, on A4 or an 80 mm receipt printer; every print is logged.
 */
export function PurchaseDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const query = usePurchase(firm.id, id)
  const [params] = useSearchParams()
  // ?billLang=hi&paper=receipt opens a specific bill layout directly; default: firm's bill language, A4
  const [language, setLanguage] = useState<'en' | 'hi'>(params.get('billLang') === 'hi' ? 'hi' : params.get('billLang') === 'en' ? 'en' : firm.defaultBillLanguage)
  const [format, setFormat] = useState<'a4' | 'receipt'>(params.get('paper') === 'receipt' ? 'receipt' : 'a4')
  const billTexts = useLanguageTexts(language)
  const [cancelling, setCancelling] = useState(false)
  const [receiving, setReceiving] = useState(false)
  const [changingDetails, setChangingDetails] = useState(false)
  const [undoing, setUndoing] = useState<StockReceipt | null>(null)
  const [actionKey, setActionKey] = useState(newActionKey)   // renewed each time a dialog opens
  const start = () => setActionKey(newActionKey())

  if (query.isPending) return <div className="space-y-6"><PageHeader title={t('nav.purchases')} /><RecordSkeleton /></div>
  if (query.isError) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('nav.purchases')} />
        <Panel><EmptyState icon={FileText} message={errorText(t, query.error)}
          action={<ActionLink to="/purchases" className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</ActionLink>} /></Panel>
      </div>
    )
  }

  const purchase = query.data
  const locked = Boolean(firm.lockDate && purchase.date <= firm.lockDate)
  const isDraft = purchase.status === 'draft'
  const editLink = `/purchases/${purchase.id}/edit`

  const print = () => {
    window.print()
    // PRD 10.3: every print and reprint is logged; a failed log does not stop the print.
    purchasesApi.printed(purchase.id, language, format).catch(() => {})
    if (!USE_BACKEND) toast(t('purchaseDetail.printLogged'))
  }

  const isLocked = (date: string) => Boolean(firm.lockDate && date <= firm.lockDate)

  const receive = async (input: ReceiveInput) => {
    if (!USE_BACKEND) { toast(t('common.notSaved')); return }
    await purchasesApi.receive(firm.id, purchase.id, input, actionKey)
    toast.success(t('receiveStock.saved'))
  }

  const saveDetails = async (input: PurchaseDetailsInput) => {
    if (!USE_BACKEND) { toast(t('common.notSaved')); return }
    await purchasesApi.details(firm.id, purchase.id, input)
    toast.success(t('purchaseDetail.detailsSaved'))
  }
  const canChangeDetails = purchase.status === 'confirmed' && !locked && (can('purchase.draft') || can('purchase.confirm'))

  const cancelReceipt = async (reason: string) => {
    await purchasesApi.cancelReceipt(firm.id, purchase.id, undoing!.id, reason, actionKey)
    toast.success(t('receiveStock.cancelled'))
  }

  const cancel = async (reason: string) => {
    await purchasesApi.cancel(firm.id, purchase.id, reason, actionKey)
    toast.success(t('purchaseDetail.cancelled'))
  }

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={isDraft ? t('purchaseDetail.draftTitle') : t('purchaseDetail.title', { billNo: purchase.billNo })}
          context={
            <span className="flex flex-wrap items-center gap-2">
              <DocumentStatusBadge status={purchase.status} />
              {purchase.status === 'confirmed' && <PaymentStatusBadge status={purchase.paymentStatus} />}
              {purchase.status === 'confirmed' && <StockStatusBadge status={purchase.stockStatus} />}
              <span className="text-sm text-ink-secondary">{purchase.farmer?.name}{purchase.farmer && ' · '}{formatDate(purchase.date)}</span>
            </span>
          }
          actions={
            <>
              <ActionLink to="/purchases" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.purchases')}</ActionLink>
              {purchase.status === 'confirmed' && purchase.outstanding.gt(0) && purchase.farmer && (
                <ActionLink to={payBillPath('farmer', purchase.farmer.id, purchase.id, purchase.outstanding)} className={buttonVariants({ variant: 'secondary' })}>
                  <HandCoins aria-hidden="true" />{t('purchaseDetail.payBill')}
                </ActionLink>
              )}
              {isDraft
                ? purchase.editable && <ActionLink to={editLink} className={buttonVariants()}><Pencil aria-hidden="true" />{t('common.editDraft')}</ActionLink>
                : can('purchase.print') && <Button onClick={print} disabled={billTexts !== 'ready'}><Printer aria-hidden="true" />{t('purchaseDetail.print')}</Button>}
            </>
          }
        />
      </div>

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_340px]">
        <div className="space-y-3">
          {!isDraft && (
            <div className="no-print flex flex-wrap items-end gap-4">
              <Field label={t('purchaseDetail.billLanguage')} className="w-44">
                <Select value={language} onChange={(e) => setLanguage(e.target.value as 'en' | 'hi')} className="h-9">
                  <option value="en">English</option>
                  <option value="hi">हिंदी</option>
                </Select>
              </Field>
              <fieldset>
                <legend className="mb-1.5 text-label font-medium text-ink">{t('purchaseDetail.format')}</legend>
                <div className="inline-flex rounded-md border border-line bg-surface p-0.5">
                  {(['a4', 'receipt'] as const).map((f) => (
                    <button key={f} type="button" aria-pressed={format === f} onClick={() => setFormat(f)}
                      className={cn('rounded px-3 py-1.5 text-sm', format === f ? 'bg-primary-subtle font-medium text-primary' : 'text-ink-secondary hover:text-ink')}>
                      {t(`purchaseDetail.${f}`)}
                    </button>
                  ))}
                </div>
              </fieldset>
            </div>
          )}

          {isDraft ? (
            <Panel><EmptyState icon={FileText} message={t('purchaseDetail.draftNoBill')}
              action={purchase.editable ? <ActionLink to={editLink} className={buttonVariants()}>{t('common.editDraft')}</ActionLink> : undefined} /></Panel>
          ) : (
            <div className="overflow-x-auto rounded-lg border border-line bg-white print:overflow-visible print:border-0">
              {billTexts === 'ready'
                ? <PurchaseBill purchase={purchase} firm={firm} language={language} format={format} />
                : billTexts === 'loading' ? <ListSkeleton rows={8} />
                : <p role="alert" className="px-4 py-10 text-center text-sm text-danger">{t('errors.NETWORK_ERROR')}</p>}
            </div>
          )}
        </div>

        <aside className="no-print space-y-4">
          <Panel>
            <PanelHeader title={t('purchaseDetail.detailsTitle')}
              actions={canChangeDetails ? <Button size="sm" variant="ghost" onClick={() => setChangingDetails(true)}><Pencil aria-hidden="true" />{t('purchaseDetail.changeDetails')}</Button> : undefined} />
            <PanelBody className="space-y-2">
              <Sum label={t('newPurchase.fields.lotRef')} value={purchase.details.lotRef || '–'} />
              {(['variety', 'quality', 'vehicleNo', 'weighmentRef'] as const).filter((k) => purchase.details[k]).map((k) => (
                <Sum key={k} muted label={t(`newPurchase.fields.${k}`)} value={purchase.details[k]} />
              ))}
              {purchase.details.notes && <p className="text-sm whitespace-pre-wrap text-ink-secondary">{purchase.details.notes}</p>}
            </PanelBody>
          </Panel>

          {purchase.status === 'confirmed' && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.paymentsTitle')} />
              <PanelBody className="space-y-3">
                <Sum label={t('purchaseDetail.netPayable')} value={purchase.netPayable ? formatRupees(purchase.netPayable) : '–'} />
                {purchase.payments.map((p) => (
                  <Sum key={p.id} muted label={`${p.voucherNo} · ${formatDate(p.date)}`} value={`− ${formatRupees(p.amount)}`} />
                ))}
                {purchase.deductedAmount.gt(0) && (
                  <Sum muted label={t('purchaseDetail.deducted')} value={`− ${formatRupees(purchase.deductedAmount)}`} />
                )}
                {purchase.payments.length === 0 && purchase.deductedAmount.isZero() && <p className="text-sm text-ink-secondary">{t('purchaseDetail.noPayments')}</p>}
                <div className="border-t border-line pt-3">
                  <Sum strong label={t('purchaseDetail.outstanding')} value={formatRupees(purchase.outstanding)} />
                </div>
              </PanelBody>
            </Panel>
          )}

          {purchase.status === 'confirmed' && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.stockTitle')} actions={<StockStatusBadge status={purchase.stockStatus} />} />
              <PanelBody className="space-y-3">
                {purchase.receipts.length === 0 && <p className="text-sm text-ink-secondary">{t('receiveStock.none')}</p>}
                {purchase.receipts.map((r) => (
                  <div key={r.id} className={cn('text-sm', r.cancelled && 'text-ink-secondary')}>
                    <div className="flex items-baseline justify-between gap-3">
                      <span className={cn(r.cancelled && 'line-through')}>{formatDate(r.date)} · {r.godown?.name}</span>
                      <span className={cn('tabular shrink-0', r.cancelled && 'line-through')}>{formatKg(r.quantityKg, t('common.kg'))}</span>
                    </div>
                    {r.notes && <p className="text-ink-secondary">{r.notes}</p>}
                    {r.cancelled && r.cancelReason && <p className="text-danger">{t('purchaseDetail.cancelledNote', { reason: r.cancelReason })}</p>}
                    {!r.cancelled && can('stock_receipt.cancel') && (
                      <button type="button" disabled={isLocked(r.date)} onClick={() => { start(); setUndoing(r) }}
                        className="text-xs font-medium text-danger hover:underline disabled:cursor-not-allowed disabled:text-ink-secondary disabled:no-underline">
                        {t('receiveStock.cancel')}
                      </button>
                    )}
                  </div>
                ))}
                {purchase.pendingKg.gt(0) && (
                  <div className="space-y-2 border-t border-line pt-3">
                    <Sum strong label={t('receiveStock.pending')} value={formatKg(purchase.pendingKg, t('common.kg'))} />
                    {can('stock_receipt.receive') && (
                      <Button variant="secondary" className="w-full" onClick={() => { start(); setReceiving(true) }}>
                        <PackageCheck aria-hidden="true" />{t('receiveStock.open')}
                      </Button>
                    )}
                  </div>
                )}
              </PanelBody>
            </Panel>
          )}

          {purchase.expenses.length > 0 && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.expensesTitle')} />
              <PanelBody className="space-y-2">
                {purchase.expenses.map((e) => (
                  <div key={e.id} className={cn('flex items-baseline justify-between gap-3 text-sm', e.cancelled && 'text-ink-secondary line-through')}>
                    <span>{e.voucherNo} · {e.category}</span>
                    <span className="flex items-baseline gap-2">
                      <span className="tabular">{formatRupees(e.amount)}</span>
                      {!e.cancelled && <Badge tone={e.paid ? 'success' : 'warning'}>{t(e.paid ? 'purchaseDetail.expensePaid' : 'purchaseDetail.expenseUnpaid')}</Badge>}
                    </span>
                  </div>
                ))}
              </PanelBody>
            </Panel>
          )}

          {purchase.status !== 'draft' && can('deduction.view') && <PurchaseDeductions purchase={purchase} />}

          <Panel>
            <PanelHeader title={t('purchaseDetail.historyTitle')} />
            <PanelBody>
              <ul className="space-y-2 text-sm">
                {purchase.createdBy && <li>{t('purchaseDetail.created', { name: purchase.createdBy })}</li>}
                {purchase.confirmedBy && purchase.confirmedAt && (
                  <li>{t('purchaseDetail.confirmed', { name: purchase.confirmedBy, date: formatDateTime(purchase.confirmedAt) })}</li>
                )}
                {purchase.status === 'cancelled' && purchase.cancelReason && (
                  <li className="text-danger">{t('purchaseDetail.cancelledNote', { reason: purchase.cancelReason })}</li>
                )}
              </ul>
            </PanelBody>
          </Panel>

          {purchase.status === 'confirmed' && can('purchase.cancel') && (
            <div>
              <Button variant="secondary" className="w-full border-danger text-danger hover:bg-danger-subtle" disabled={locked} onClick={() => { start(); setCancelling(true) }}>
                <Ban aria-hidden="true" />{t('purchases.cancelPurchase')}
              </Button>
              {locked && <p className="mt-1.5 text-xs text-ink-secondary">{t('purchases.cancelLocked')}</p>}
            </div>
          )}
        </aside>
      </div>

      <CancelPurchaseDialog purchase={cancelling ? purchase : null} onClose={() => setCancelling(false)}
        onConfirm={USE_BACKEND ? cancel : undefined} />
      {changingDetails && <PurchaseDetailsDialog purchase={purchase} onClose={() => setChangingDetails(false)} onSave={saveDetails} />}
      {purchase.status === 'confirmed' && purchase.pendingKg.gt(0) && (
        <ReceiveStockDialog purchase={purchase} open={receiving} onClose={() => setReceiving(false)} onSave={receive} />
      )}
      <CancelRecordDialog
        open={undoing !== null}
        onClose={() => setUndoing(null)}
        title={t('receiveStock.cancelTitle')}
        description={undoing ? t('receiveStock.cancelBody', { weight: formatKg(undoing.quantityKg, t('common.kg')),
          godown: undoing.godown?.name ?? '', date: formatDate(undoing.date) }) : ''}
        confirmLabel={t('receiveStock.cancelConfirm')}
        onConfirm={USE_BACKEND ? cancelReceipt : undefined}
      />
    </div>
  )
}

function Sum({ label, value, strong, muted }: { label: ReactNode; value: ReactNode; strong?: boolean; muted?: boolean }) {
  return (
    <div className={cn('flex items-baseline justify-between gap-3 text-sm', strong && 'font-semibold', muted && 'text-ink-secondary')}>
      <span>{label}</span>
      <span className={cn('tabular', typeof value === 'string' && value.length > 24 ? 'min-w-0 break-words text-right' : 'shrink-0')}>{value}</span>
    </div>
  )
}

/**
 * Additional deductions linked to this purchase (PRD 12.4-12.6): an approved one settles part of the bill.
 * Asked for here; decided on the farmer's page or the deductions register.
 */
function PurchaseDeductions({ purchase }: { purchase: PurchaseRecord }) {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const [requesting, setRequesting] = useState(false)
  const list = useDeductions(firm.id, { ...NO_DEDUCTION_FILTERS, purchase: purchase.id }, 1, 200)
  const rows = list.data?.items ?? []
  const canRequest = can('deduction.request') && purchase.status === 'confirmed' && purchase.outstanding.gt(0) && purchase.farmer !== null
  if (rows.length === 0 && !canRequest) return null

  return (
    <Panel>
      <PanelHeader title={t('purchaseDetail.deductionsTitle')}
        actions={canRequest ? <Button size="sm" variant="ghost" onClick={() => setRequesting(true)}><MinusCircle aria-hidden="true" />{t('deductions.request')}</Button> : undefined} />
      <PanelBody className="space-y-3">
        {rows.length === 0 && <p className="text-sm text-ink-secondary">{t('farmerDetail.noDeductions')}</p>}
        {rows.map((d) => (
          <div key={d.id} className={cn('text-sm', (d.status === 'rejected' || d.status === 'cancelled') && 'text-ink-secondary')}>
            <div className="flex items-baseline justify-between gap-3">
              <span className={cn('tabular font-medium', (d.status === 'rejected' || d.status === 'cancelled') && 'line-through')}>{formatRupees(d.amount)}</span>
              <DeductionStatusBadge status={d.status} />
            </div>
            <p className="text-ink-secondary">{d.reason}</p>
            <p className="text-xs text-ink-secondary">{formatDate(d.date)}{d.requestedBy ? ` · ${t('deductions.by', { name: d.requestedBy })}` : ''}</p>
          </div>
        ))}
        {rows.some((d) => d.status === 'pending') && purchase.farmer && (
          <ActionLink to={`/farmers/${purchase.farmer.id}?tab=deductions`} className="block text-sm text-primary hover:underline">{t('deductions.decideOnFarmer')}</ActionLink>
        )}
      </PanelBody>
      {canRequest && purchase.farmer && (
        <RequestDeductionDialog open={requesting} onOpenChange={setRequesting} farmer={purchase.farmer} purchaseId={purchase.id}
          bills={[{ id: purchase.id, label: `${purchase.billNo ?? ''} · ${formatDate(purchase.date)}`, outstanding: purchase.outstanding }]} />
      )}
    </Panel>
  )
}
