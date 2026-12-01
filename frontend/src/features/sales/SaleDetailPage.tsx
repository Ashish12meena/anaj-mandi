import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Ban, FileText, Pencil, Printer } from 'lucide-react'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { DocumentStatusBadge, PaymentStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { currentUser, godowns } from '@/mocks/data'
import { clientReceipts, findSale, stockOf } from '@/mocks/stock'
import { findClientById } from '@/mocks/clientStore'
import { SaleBill } from './components/SaleBill'
import { CancelSaleDialog } from './components/CancelSaleDialog'

const formatDateTime = (iso: string) => `${formatDate(iso.slice(0, 10))} ${iso.slice(11, 16)}`

/**
 * Sale detail with bill preview - guideline 8.23, PRD 14.5. The side panels show what the client
 * never sees: cost of goods, firm-paid charges and the margin on this sale.
 */
export function SaleDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const sale = findSale(id)
  const [params] = useSearchParams()
  const [language, setLanguage] = useState<'en' | 'hi'>(params.get('billLang') === 'hi' ? 'hi' : params.get('billLang') === 'en' ? 'en' : firm.defaultBillLanguage)
  const [format, setFormat] = useState<'a4' | 'receipt'>(params.get('paper') === 'receipt' ? 'receipt' : 'a4')
  const [cancelling, setCancelling] = useState(false)

  if (!sale) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('nav.sales')} />
        <Panel><EmptyState icon={FileText} message={t('saleDetail.notFound')}
          action={<Link to="/sales" className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</Link>} /></Panel>
      </div>
    )
  }

  const client = findClientById(sale.clientId)
  const godown = godowns.find((g) => g.id === sale.godownId)!
  const receipts = clientReceipts.filter((r) => r.allocations.some((a) => a.saleId === sale.id))
  const isOwner = currentUser.role === 'owner'
  const locked = Boolean(firm.lockDate && sale.date <= firm.lockDate)
  const isDraft = sale.status === 'draft'
  const confirmed = sale.status === 'confirmed'

  const print = () => { window.print(); toast(t('purchaseDetail.printLogged')) }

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
                {client ? <Link to={`/clients/${client.id}`} className="text-primary hover:underline">{client.name}</Link> : null} · {formatDate(sale.date)}
              </span>
            </span>
          }
          actions={
            <>
              <Link to="/sales" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.sales')}</Link>
              {isDraft
                ? <Link to="/sales/new" className={buttonVariants()}><Pencil aria-hidden="true" />{t('common.editDraft')}</Link>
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
            <Panel><EmptyState icon={FileText} message={t('saleDetail.draftNoBill')}
              action={<Link to="/sales/new" className={buttonVariants()}>{t('common.editDraft')}</Link>} /></Panel>
          ) : (
            <div className="overflow-x-auto rounded-lg border border-line bg-white print:overflow-visible print:border-0">
              <SaleBill sale={sale} client={client} firm={firm} language={language} format={format} />
            </div>
          )}
        </div>

        <aside className="no-print space-y-4">
          {confirmed && (
            <Panel>
              <PanelHeader title={t('saleDetail.receiptsTitle')} />
              <PanelBody className="space-y-3">
                <Sum label={t('saleDetail.receivable')} value={formatRupees(sale.netReceivable)} />
                {receipts.map((r) => (
                  <Sum key={r.id} muted label={`${r.voucherNo} · ${formatDate(r.date)}`}
                    value={`− ${formatRupees(r.allocations.find((a) => a.saleId === sale.id)!.amount)}`} />
                ))}
                {receipts.length === 0 && <p className="text-sm text-ink-secondary">{t('saleDetail.noReceipts')}</p>}
                <div className="border-t border-line pt-3">
                  <Sum strong label={t('saleDetail.outstanding')} value={formatRupees(sale.outstanding)} />
                </div>
              </PanelBody>
            </Panel>
          )}

          {!isDraft && (
            <Panel>
              <PanelHeader title={t('saleDetail.costTitle')} description={t('saleDetail.marginNote')} />
              <PanelBody className="space-y-3">
                <Sum label={t('saleDetail.receivable')} value={formatRupees(sale.netReceivable)} />
                <Sum muted label={t('newSale.calc.cogs')} value={`− ${formatRupees(sale.costOfGoods)}`} />
                {sale.preview.firmChargesTotal.gt(0) && (
                  <Sum muted label={t('newSale.calc.firmCharges')} value={`− ${formatRupees(sale.preview.firmChargesTotal)}`} />
                )}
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
                <Sum label={t('saleBill.godown')} value={godown.name_en} />
                <Sum label={t('saleBill.quantity')} value={formatKg(sale.quantity, t('common.kg'))} />
                <Sum muted label={t('saleDetail.stockLeft', { godown: godown.name_en })} value={formatKg(stockOf(sale.godownId, sale.cropId).availableKg, t('common.kg'))} />
                <Link to={`/stock-movements?godown=${sale.godownId}&crop=${sale.cropId}`} className="inline-block text-sm font-medium text-primary hover:underline">
                  {t('stock.movements')}
                </Link>
              </PanelBody>
            </Panel>
          )}

          <Panel>
            <PanelHeader title={t('purchaseDetail.historyTitle')} />
            <PanelBody>
              <ul className="space-y-2 text-sm">
                <li>{t('purchaseDetail.created', { name: sale.createdBy })}</li>
                {sale.confirmedBy && sale.confirmedAt && (
                  <li>{t('purchaseDetail.confirmed', { name: sale.confirmedBy, date: formatDateTime(sale.confirmedAt) })}</li>
                )}
                {sale.status === 'cancelled' && sale.cancelReason && (
                  <li className="text-danger">{t('purchaseDetail.cancelledNote', { reason: sale.cancelReason })}</li>
                )}
              </ul>
            </PanelBody>
          </Panel>

          {confirmed && isOwner && (
            <div>
              <Button variant="secondary" className="w-full border-danger text-danger hover:bg-danger-subtle" disabled={locked} onClick={() => setCancelling(true)}>
                <Ban aria-hidden="true" />{t('sales.cancelSale')}
              </Button>
              {locked && <p className="mt-1.5 text-xs text-ink-secondary">{t('purchases.cancelLocked')}</p>}
            </div>
          )}
        </aside>
      </div>

      <CancelSaleDialog sale={cancelling ? sale : null} onClose={() => setCancelling(false)} />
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
