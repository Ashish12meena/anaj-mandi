import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Ban, FileText, HandCoins, Pencil, Printer } from 'lucide-react'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { DocumentStatusBadge, PaymentStatusBadge, StockStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { currentUser, godowns } from '@/mocks/data'
import { deductionRequests, farmerPayments, findPurchase } from '@/mocks/transactions'
import { findFarmer } from '@/mocks/farmerStore'
import { PurchaseBill } from './components/PurchaseBill'
import { payBillPath } from '@/features/payments/partyMoney'
import { CancelPurchaseDialog } from './components/CancelPurchaseDialog'

/** "2026-11-28T16:05:00+05:30" -> "28-11-2026 16:05" (stored in India time). */
const formatDateTime = (iso: string) => `${formatDate(iso.slice(0, 10))} ${iso.slice(11, 16)}`

/**
 * Purchase detail with bill preview - guideline 8.23, PRD 10.1-10.3.
 * The bill can be printed in English or Hindi, on A4 or an 80 mm receipt printer.
 */
export function PurchaseDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const purchase = findPurchase(id)
  const [params] = useSearchParams()
  // ?billLang=hi&paper=receipt opens a specific bill layout directly; default: firm's bill language, A4
  const [language, setLanguage] = useState<'en' | 'hi'>(params.get('billLang') === 'hi' ? 'hi' : params.get('billLang') === 'en' ? 'en' : firm.defaultBillLanguage)
  const [format, setFormat] = useState<'a4' | 'receipt'>(params.get('paper') === 'receipt' ? 'receipt' : 'a4')
  const [cancelling, setCancelling] = useState(false)

  if (!purchase) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('nav.purchases')} />
        <Panel><EmptyState icon={FileText} message={t('purchaseDetail.notFound')}
          action={<Link to="/purchases" className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</Link>} /></Panel>
      </div>
    )
  }

  const farmer = findFarmer(purchase.farmerId)
  const godown = godowns.find((g) => g.id === purchase.godownId)
  const payments = farmerPayments.filter((p) => p.allocations.some((a) => a.purchaseId === purchase.id))
  const deductions = deductionRequests.filter((d) => d.purchaseId === purchase.id)
  const isOwner = currentUser.role === 'owner'
  const locked = Boolean(firm.lockDate && purchase.date <= firm.lockDate)
  const isDraft = purchase.status === 'draft'

  const print = () => {
    window.print()
    toast(t('purchaseDetail.printLogged'))   // PRD 10.3: reprints are logged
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
              <span className="text-sm text-ink-secondary">{farmer?.name} · {formatDate(purchase.date)}</span>
            </span>
          }
          actions={
            <>
              <Link to="/purchases" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.purchases')}</Link>
              {purchase.status === 'confirmed' && purchase.outstanding.gt(0) && (
                <Link to={payBillPath('farmer', purchase.farmerId, purchase.id, purchase.outstanding)} className={buttonVariants({ variant: 'secondary' })}>
                  <HandCoins aria-hidden="true" />{t('purchaseDetail.payBill')}
                </Link>
              )}
              {isDraft
                ? <Link to="/purchases/new" className={buttonVariants()}><Pencil aria-hidden="true" />{t('common.editDraft')}</Link>
                : <Button onClick={print}><Printer aria-hidden="true" />{t('purchaseDetail.print')}</Button>}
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
              action={<Link to="/purchases/new" className={buttonVariants()}>{t('common.editDraft')}</Link>} /></Panel>
          ) : (
            <div className="overflow-x-auto rounded-lg border border-line bg-white print:overflow-visible print:border-0">
              <PurchaseBill purchase={purchase} farmer={farmer} firm={firm} language={language} format={format} />
            </div>
          )}
        </div>

        <aside className="no-print space-y-4">
          {purchase.status === 'confirmed' && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.paymentsTitle')} />
              <PanelBody className="space-y-3">
                <Sum label={t('purchaseDetail.netPayable')} value={formatRupees(purchase.netPayable)} />
                {payments.map((p) => (
                  <Sum key={p.id} muted label={`${p.voucherNo} · ${formatDate(p.date)}`}
                    value={`− ${formatRupees(p.allocations.find((a) => a.purchaseId === purchase.id)!.amount)}`} />
                ))}
                {payments.length === 0 && <p className="text-sm text-ink-secondary">{t('purchaseDetail.noPayments')}</p>}
                <div className="border-t border-line pt-3">
                  <Sum strong label={t('purchaseDetail.outstanding')} value={formatRupees(purchase.outstanding)} />
                </div>
              </PanelBody>
            </Panel>
          )}

          {purchase.status === 'confirmed' && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.stockTitle')} />
              <PanelBody className="flex items-center justify-between gap-3">
                <span className="text-sm">{t('purchaseDetail.godown')}: {godown?.name_en}</span>
                <StockStatusBadge status={purchase.stockStatus} />
              </PanelBody>
            </Panel>
          )}

          {deductions.length > 0 && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.deductionsTitle')} />
              <PanelBody className="space-y-3">
                {deductions.map((d) => (
                  <div key={d.id} className="text-sm">
                    <div className="flex items-baseline justify-between gap-3">
                      <span className="font-medium">{formatRupees(d.amount)}</span>
                      <Badge tone={d.status === 'pending' ? 'warning' : d.status === 'approved' ? 'success' : 'neutral'}>
                        {t(`farmerDetail.deductionStatus.${d.status}`)}
                      </Badge>
                    </div>
                    <p className="text-ink-secondary">{d.reason}</p>
                  </div>
                ))}
              </PanelBody>
            </Panel>
          )}

          <Panel>
            <PanelHeader title={t('purchaseDetail.historyTitle')} />
            <PanelBody>
              <ul className="space-y-2 text-sm">
                <li>{t('purchaseDetail.created', { name: purchase.createdBy })}</li>
                {purchase.confirmedBy && purchase.confirmedAt && (
                  <li>{t('purchaseDetail.confirmed', { name: purchase.confirmedBy, date: formatDateTime(purchase.confirmedAt) })}</li>
                )}
                {purchase.status === 'cancelled' && purchase.cancelReason && (
                  <li className="text-danger">{t('purchaseDetail.cancelledNote', { reason: purchase.cancelReason })}</li>
                )}
              </ul>
            </PanelBody>
          </Panel>

          {purchase.status === 'confirmed' && isOwner && (
            <div>
              <Button variant="secondary" className="w-full border-danger text-danger hover:bg-danger-subtle" disabled={locked} onClick={() => setCancelling(true)}>
                <Ban aria-hidden="true" />{t('purchases.cancelPurchase')}
              </Button>
              {locked && <p className="mt-1.5 text-xs text-ink-secondary">{t('purchases.cancelLocked')}</p>}
            </div>
          )}
        </aside>
      </div>

      <CancelPurchaseDialog purchase={cancelling ? purchase : null} onClose={() => setCancelling(false)} />
    </div>
  )
}

function Sum({ label, value, strong, muted }: { label: ReactNode; value: ReactNode; strong?: boolean; muted?: boolean }) {
  return (
    <div className={cn('flex items-baseline justify-between gap-3 text-sm', strong && 'font-semibold', muted && 'text-ink-secondary')}>
      <span>{label}</span>
      <span className="tabular shrink-0">{value}</span>
    </div>
  )
}
