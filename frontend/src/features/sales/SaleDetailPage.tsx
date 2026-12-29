import { useState, type ReactNode } from 'react'
import Decimal from 'decimal.js'
import { useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Ban, FileText, Pencil, Printer } from 'lucide-react'
import { toast } from 'sonner'
import { ListSkeleton, RecordSkeleton } from '@/components/feedback/Skeleton'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { DocumentStatusBadge, PaymentStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useLanguageTexts } from '@/i18n/useLanguageTexts'
import { useFirm } from '@/app/providers/FirmProvider'
import { USE_BACKEND } from '@/app/config'
import { formatDate, formatDateTime, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { errorText } from '@/services/api/errorText'
import { newActionKey } from '@/services/api/client'
import { SaleBill } from './components/SaleBill'
import { CancelSaleDialog } from './components/CancelSaleDialog'
import { salesApi, useSale } from './sales'

/**
 * Sale detail with bill preview - guideline 8.23, PRD 14.5. The side panels show what the client
 * never sees: cost of goods, firm-paid charges and the margin on this sale.
 */
export function SaleDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const query = useSale(firm.id, id)
  const [params] = useSearchParams()
  const [language, setLanguage] = useState<'en' | 'hi'>(params.get('billLang') === 'hi' ? 'hi' : params.get('billLang') === 'en' ? 'en' : firm.defaultBillLanguage)
  const [format, setFormat] = useState<'a4' | 'receipt'>(params.get('paper') === 'receipt' ? 'receipt' : 'a4')
  const billTexts = useLanguageTexts(language)
  const [cancelling, setCancelling] = useState(false)
  const [cancelKey, setCancelKey] = useState(newActionKey)   // renewed each time the dialog opens

  if (query.isPending) return <div className="space-y-6"><PageHeader title={t('nav.sales')} /><RecordSkeleton /></div>
  if (query.isError) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('nav.sales')} />
        <Panel><EmptyState icon={FileText} message={errorText(t, query.error)}
          action={<ActionLink to="/sales" className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</ActionLink>} /></Panel>
      </div>
    )
  }

  const sale = query.data
  const { client, godown, crop } = sale
  const locked = Boolean(firm.lockDate && sale.date <= firm.lockDate)
  const isDraft = sale.status === 'draft'
  const confirmed = sale.status === 'confirmed'
  const editLink = `/sales/${sale.id}/edit`
  const quantity = sale.quantity ?? new Decimal(0)

  const print = () => {
    window.print()
    // PRD 10.3: every print and reprint is logged; a failed log does not stop the print.
    salesApi.printed(sale.id, language, format).catch(() => {})
    if (!USE_BACKEND) toast(t('purchaseDetail.printLogged'))
  }

  const cancel = async (reason: string) => {
    await salesApi.cancel(firm.id, sale.id, reason, cancelKey)
    toast.success(t('saleDetail.cancelled'))
  }

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={isDraft ? t('saleDetail.draftTitle') : t('saleDetail.title', { billNo: sale.saleNo })}
          context={
            <span className="flex flex-wrap items-center gap-2">
              <DocumentStatusBadge status={sale.status} />
              {confirmed && <PaymentStatusBadge status={sale.paymentStatus} receipt />}
              <span className="text-sm text-ink-secondary">
                {client ? <><RecordLink to={`/clients/${client.id}`} className="text-primary hover:underline">{client.name}</RecordLink> · </> : null}{formatDate(sale.date)}
              </span>
            </span>
          }
          actions={
            <>
              <ActionLink to="/sales" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.sales')}</ActionLink>
              {isDraft
                ? sale.editable && <ActionLink to={editLink} className={buttonVariants()}><Pencil aria-hidden="true" />{t('common.editDraft')}</ActionLink>
                : can('sale.print') && <Button onClick={print} disabled={billTexts !== 'ready'}><Printer aria-hidden="true" />{t('purchaseDetail.print')}</Button>}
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
            <Panel><EmptyState icon={FileText} message={t('saleDetail.draftNoBill')}
              action={sale.editable ? <ActionLink to={editLink} className={buttonVariants()}>{t('common.editDraft')}</ActionLink> : undefined} /></Panel>
          ) : (
            <div className="overflow-x-auto rounded-lg border border-line bg-white print:overflow-visible print:border-0">
              {billTexts === 'ready'
                ? <SaleBill sale={sale} firm={firm} language={language} format={format} />
                : billTexts === 'loading' ? <ListSkeleton rows={8} />
                : <p role="alert" className="px-4 py-10 text-center text-sm text-danger">{t('errors.NETWORK_ERROR')}</p>}
            </div>
          )}
        </div>

        <aside className="no-print space-y-4">
          {confirmed && (
            <Panel>
              <PanelHeader title={t('saleDetail.receiptsTitle')} />
              <PanelBody className="space-y-3">
                <Sum label={t('saleDetail.receivable')} value={formatRupees(sale.netReceivable ?? '0')} />
                {sale.receipts.map((r) => (
                  <Sum key={r.id} muted label={`${r.voucherNo} · ${formatDate(r.date)}`} value={`− ${formatRupees(r.amount)}`} />
                ))}
                {sale.receipts.length === 0 && <p className="text-sm text-ink-secondary">{t('saleDetail.noReceipts')}</p>}
                <div className="border-t border-line pt-3">
                  <Sum strong label={t('saleDetail.outstanding')} value={formatRupees(sale.outstanding)} />
                </div>
              </PanelBody>
            </Panel>
          )}

          {!isDraft && sale.costOfGoods && sale.margin && (
            <Panel>
              <PanelHeader title={t('saleDetail.costTitle')} description={t('saleDetail.marginNote')} />
              <PanelBody className="space-y-3">
                <Sum label={t('saleDetail.receivable')} value={formatRupees(sale.netReceivable ?? '0')} />
                <Sum muted label={t('newSale.calc.cogs')} value={`− ${formatRupees(sale.costOfGoods)}`} />
                {sale.preview.firmChargesTotal.gt(0) && (
                  <Sum muted label={t('newSale.calc.firmCharges')} value={`− ${formatRupees(sale.preview.firmChargesTotal)}`} />
                )}
                {sale.expenses.filter((e) => !e.cancelled).map((e) => (
                  <Sum key={e.id} muted label={`${e.voucherNo} · ${e.category}`}
                    value={e.paid ? formatRupees(e.amount) : `${formatRupees(e.amount)} · ${t('saleDetail.expenseUnpaid')}`} />
                ))}
                <div className="border-t border-line pt-3">
                  <Sum strong label={t('newSale.calc.margin')} value={
                    <span className={cn(sale.margin.isNegative() && 'text-danger')}>{formatRupees(sale.margin)}</span>
                  } />
                </div>
              </PanelBody>
            </Panel>
          )}

          {!isDraft && (
            <Panel>
              <PanelHeader title={t('purchaseDetail.stockTitle')} />
              <PanelBody className="space-y-3">
                <Sum label={t('saleBill.godown')} value={godown?.name ?? '–'} />
                <Sum label={t('saleBill.quantity')} value={formatKg(quantity, t('common.kg'))} />
                {sale.stock && confirmed && (
                  <Sum muted label={t('saleDetail.costPerKg')} value={`${formatRupees(sale.stock.avgCostPerKg)}/${t('common.kg')}`} />
                )}
                <ActionLink to={`/stock-movements?godown=${godown?.id ?? ''}&crop=${crop?.id ?? ''}`} className="inline-block text-sm font-medium text-primary hover:underline">
                  {t('stock.movements')}
                </ActionLink>
              </PanelBody>
            </Panel>
          )}

          <Panel>
            <PanelHeader title={t('purchaseDetail.historyTitle')} />
            <PanelBody>
              <ul className="space-y-2 text-sm">
                {sale.createdBy && <li>{t('purchaseDetail.created', { name: sale.createdBy })}</li>}
                {sale.confirmedBy && sale.confirmedAt && (
                  <li>{t('purchaseDetail.confirmed', { name: sale.confirmedBy, date: formatDateTime(sale.confirmedAt) })}</li>
                )}
                {sale.status === 'cancelled' && sale.cancelReason && (
                  <li className="text-danger">{t('purchaseDetail.cancelledNote', { reason: sale.cancelReason })}</li>
                )}
              </ul>
            </PanelBody>
          </Panel>

          {confirmed && can('sale.cancel') && (
            <div>
              <Button variant="secondary" className="w-full border-danger text-danger hover:bg-danger-subtle" disabled={locked} onClick={() => { setCancelKey(newActionKey()); setCancelling(true) }}>
                <Ban aria-hidden="true" />{t('sales.cancelSale')}
              </Button>
              {locked && <p className="mt-1.5 text-xs text-ink-secondary">{t('purchases.cancelLocked')}</p>}
            </div>
          )}
        </aside>
      </div>

      <CancelSaleDialog sale={cancelling ? sale : null} onClose={() => setCancelling(false)} onConfirm={USE_BACKEND ? cancel : undefined} />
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
