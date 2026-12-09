import { useTranslation } from 'react-i18next'
import Decimal from 'decimal.js'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatNumber, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import type { Firm } from '@/mocks/data'
import { businessToday } from '@/features/purchases/purchases'
import type { SaleRecord } from '../sales'
import { chargeBasisText } from '@/features/purchases/components/chargeText'
import { Info, Line, Signature } from '@/features/purchases/components/PurchaseBill'

/**
 * Client / mill sale bill - PRD 14.5, guideline 8.23. Built from the saved calculation snapshot.
 * Only the lines deducted from the client bill are printed: freight the firm pays, cost of goods
 * and margin are the firm's own figures and never appear on the client's copy.
 */
export function SaleBill({ sale, firm, language, format }: {
  sale: SaleRecord
  firm: Firm
  language: 'en' | 'hi'
  format: 'a4' | 'receipt'
}) {
  const { i18n } = useTranslation()
  const t = i18n.getFixedT(language)
  const s = sale.preview
  const kg = t('common.kg')
  const qtl = t('common.qtl')
  const receipt = format === 'receipt'
  const { client, crop, godown, details: d } = sale
  const quantity = sale.quantity ?? new Decimal(0)
  const perUnit = sale.rateUnit === 'per_kg' ? t('common.perKg') : t('common.perQtl')
  const today = businessToday()
  const cancelled = sale.status === 'cancelled'

  return (
    <article
      lang={language}
      className={cn('relative mx-auto bg-white text-ink', receipt ? 'w-[80mm] p-3 text-[11px] leading-snug' : 'w-full max-w-[210mm] p-10 text-[13px] print:p-0')}
    >
      <style>{receipt ? '@page { size: 80mm auto; margin: 4mm; }' : '@page { size: A4; margin: 14mm; }'}</style>

      {cancelled && (
        <div aria-hidden="true" className="pointer-events-none absolute inset-0 flex items-center justify-center overflow-hidden">
          <span className={cn('-rotate-[24deg] rounded-lg border-4 border-danger/60 px-6 py-2 font-bold tracking-widest text-danger/60', receipt ? 'text-3xl' : 'text-7xl')}>
            {t('bill.cancelled')}
          </span>
        </div>
      )}

      <header className={cn('border-b-2 border-ink pb-3', receipt ? 'text-center' : 'flex items-start justify-between gap-6')}>
        <div>
          <p className={cn('font-bold', receipt ? 'text-sm' : 'text-xl')}>{firm.name}</p>
          <p className="text-ink-secondary">{firm.address}</p>
          <p className="text-ink-secondary">{t('bill.mobile')}: {firm.mobile} · {firm.businessInfo}</p>
        </div>
        <div className={receipt ? 'mt-2' : 'text-right'}>
          <p className={cn('font-semibold uppercase', receipt ? 'text-xs' : 'text-base')}>{t('saleBill.title')}</p>
          <p className="tabular">{t('bill.billNo')}: <strong>{sale.saleNo}</strong></p>
          <p className="tabular">{t('bill.date')}: {formatDate(sale.date)}</p>
        </div>
      </header>

      {cancelled && sale.cancelReason && <p className="mt-2 font-semibold text-danger">{t('bill.cancelledReason', { reason: sale.cancelReason })}</p>}

      <section className={cn('grid gap-x-6 gap-y-1 border-b border-line py-3', receipt ? 'grid-cols-1' : 'grid-cols-2')}>
        <Info label={t('saleBill.client')}><strong>{client?.name}</strong></Info>
        <Info label={t('bill.crop')}>{crop ? pickName(crop, language) : ''}</Info>
        <Info label={t('saleBill.place')}>{client?.village}</Info>
        <Info label={t('saleBill.godown')}>{godown?.name}</Info>
        <Info label={t('bill.mobile')}>{client?.mobile}</Info>
        {d.vehicleNo && <Info label={t('bill.vehicleNo')}>{d.vehicleNo}</Info>}
        {d.clientRef && <Info label={t('saleBill.clientRef')}>{d.clientRef}</Info>}
      </section>

      <section className="border-b border-line py-3">
        {sale.bagCount && <Line label={t('bill.bags')} value={formatNumber(sale.bagCount, 0)} />}
        <Line strong label={t('saleBill.quantity')} value={`${formatKg(quantity, kg)} (${formatQtl(quantity, qtl)})`} />
        <Line label={t('bill.rate')} value={`${formatRate(sale.rate)}${perUnit}`} />
        <Line strong label={t('bill.grossAmount')} value={formatRupees(sale.grossAmount ?? '0')}
          note={`${sale.rateUnit === 'per_kg' ? formatKg(quantity, kg) : formatQtl(quantity, qtl)} × ${formatRate(sale.rate)}${perUnit}`} />
        {s.invoiceLines.some((l) => !l.removed) && (
          <>
            <p className="mt-2 mb-1 font-semibold">{t('saleBill.deductions')}</p>
            {s.invoiceLines.filter((l) => !l.removed).map((l) => (
              <Line key={l.rule.id} label={pickName({ name_en: l.rule.nameEn, name_hi: l.rule.nameHi }, language)}
                note={chargeBasisText(l, t)} value={`− ${formatRupees(l.final)}`} />
            ))}
            <Line label={t('bill.totalDeductions')} value={`− ${formatRupees(s.invoiceDeductionsTotal)}`} />
          </>
        )}
      </section>

      <section className="border-b-2 border-ink py-3">
        <Line strong large label={t('saleBill.receivable')} value={formatRupees(sale.netReceivable ?? '0')} />
        {sale.paidAmount.gt(0) && !cancelled && (
          <>
            <Line label={t('saleBill.received', { date: formatDate(today) })} value={`− ${formatRupees(sale.paidAmount)}`} />
            <Line strong label={t('saleBill.balanceDue')} value={formatRupees(sale.outstanding)} />
          </>
        )}
      </section>

      <footer className={cn('pt-10', receipt ? 'space-y-8' : 'flex justify-between gap-6')}>
        <Signature>{t('saleBill.clientSignature')}</Signature>
        <Signature>{t('bill.firmSignature', { firm: firm.name })}</Signature>
      </footer>
      <p className="mt-6 text-[10px] text-ink-secondary">{t('bill.snapshotNote')} {t('bill.printed', { date: formatDate(today) })}</p>
    </article>
  )
}
