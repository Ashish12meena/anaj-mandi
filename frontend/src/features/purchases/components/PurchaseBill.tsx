import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatNumber, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import type { Firm } from '@/mocks/data'
import { businessToday, type PurchaseRecord } from '../purchases'
import { chargeBasisText } from './chargeText'

/**
 * Farmer purchase bill - PRD 10.1 / 10.3, guideline 8.23.
 * Built ONLY from the saved calculation snapshot (purchase.preview), so a reprint matches the
 * original even after settings change. Bill language is independent of the screen language.
 */
export function PurchaseBill({ purchase, firm, language, format }: {
  purchase: PurchaseRecord
  firm: Firm
  language: 'en' | 'hi'
  format: 'a4' | 'receipt'
}) {
  const { i18n } = useTranslation()
  const t = i18n.getFixedT(language)
  const s = purchase.preview
  const kg = t('common.kg')
  const qtl = t('common.qtl')
  const receipt = format === 'receipt'
  const { farmer, crop, mandi, details: d } = purchase
  const cancelled = purchase.status === 'cancelled'
  const perUnit = purchase.rateUnit === 'per_kg' ? t('common.perKg') : t('common.perQtl')
  const today = businessToday()

  return (
    <article
      lang={language}
      className={cn(
        'relative mx-auto bg-white text-ink',
        receipt ? 'w-[80mm] p-3 text-[11px] leading-snug' : 'w-full max-w-[210mm] p-10 text-[13px] print:p-0',
      )}
    >
      {/* PRD 10.3: page size follows the chosen paper */}
      <style>{receipt ? '@page { size: 80mm auto; margin: 4mm; }' : '@page { size: A4; margin: 14mm; }'}</style>

      {cancelled && (
        <div aria-hidden="true" className="pointer-events-none absolute inset-0 flex items-center justify-center overflow-hidden">
          <span className={cn('-rotate-[24deg] rounded-lg border-4 border-danger/60 px-6 py-2 font-bold tracking-widest text-danger/60', receipt ? 'text-3xl' : 'text-7xl')}>
            {t('bill.cancelled')}
          </span>
        </div>
      )}

      {/* Firm */}
      <header className={cn('border-b-2 border-ink pb-3', receipt ? 'text-center' : 'flex items-start justify-between gap-6')}>
        <div>
          <p className={cn('font-bold', receipt ? 'text-sm' : 'text-xl')}>{firm.name}</p>
          <p className="text-ink-secondary">{firm.address}</p>
          <p className="text-ink-secondary">{t('bill.mobile')}: {firm.mobile} · {firm.businessInfo}</p>
        </div>
        <div className={receipt ? 'mt-2' : 'text-right'}>
          <p className={cn('font-semibold uppercase', receipt ? 'text-xs' : 'text-base')}>{t('bill.title')}</p>
          <p className="tabular">{t('bill.billNo')}: <strong>{purchase.billNo}</strong></p>
          <p className="tabular">{t('bill.date')}: {formatDate(purchase.date)}</p>
        </div>
      </header>

      {cancelled && purchase.cancelReason && (
        <p className="mt-2 font-semibold text-danger">{t('bill.cancelledReason', { reason: purchase.cancelReason })}</p>
      )}

      {/* Farmer and lot details */}
      <section className={cn('grid gap-x-6 gap-y-1 border-b border-line py-3', receipt ? 'grid-cols-1' : 'grid-cols-2')}>
        <Info label={t('bill.farmer')}><strong>{farmer?.name}</strong></Info>
        <Info label={t('bill.mandi')}>{mandi && pickName(mandi, language)}</Info>
        <Info label={t('bill.village')}>{farmer?.village}</Info>
        <Info label={t('bill.crop')}>{crop && pickName(crop, language)}{d.variety ? ` · ${t('bill.variety')} ${d.variety}` : ''}</Info>
        <Info label={t('bill.mobile')}>{farmer?.mobile}</Info>
        {d.moisture && <Info label={t('bill.moisture')}>{d.moisture}%</Info>}
        {d.quality && <Info label={t('bill.quality')}>{d.quality}</Info>}
        {d.lotRef && <Info label={t('bill.lotRef')}>{d.lotRef}</Info>}
        {d.vehicleNo && <Info label={t('bill.vehicleNo')}>{d.vehicleNo}</Info>}
        {d.weighmentRef && <Info label={t('bill.weighmentRef')}>{d.weighmentRef}</Info>}
      </section>

      {/* Weights */}
      <section className="border-b border-line py-3">
        {purchase.bagCount && (
          <Line label={t('bill.bags')} value={s.partBagCounted ? t('bill.bagsWithPart', { bags: formatNumber(purchase.bagCount, 0) }) : formatNumber(purchase.bagCount, 0)} />
        )}
        {purchase.weightMode === 'bags' && s.bagWeight && <Line label={t('bill.bagWeight')} value={formatKg(s.bagWeight.value, kg)} />}
        {s.extraWeight && !s.extraWeight.isZero() && <Line label={t('bill.extraWeight')} value={`+ ${formatKg(s.extraWeight, kg)}`} />}
        <Line label={t('bill.grossWeight')} value={formatKg(s.grossWeight!.value, kg)} />
        {s.weightDeduction && !s.weightDeduction.value.isZero() && (
          <Line label={t('bill.weightDeduction')} value={`− ${formatKg(s.weightDeduction.value, kg)}`} />
        )}
        <Line strong label={t('bill.netWeight')} value={`${formatKg(s.netWeight!.value, kg)} (${formatQtl(s.netWeight!.value, qtl)})`} />
      </section>

      {/* Amount and deductions */}
      <section className="border-b border-line py-3">
        <Line label={t('bill.rate')} value={`${formatRate(purchase.rate)}${perUnit}`} />
        <Line strong label={t('bill.grossAmount')} value={formatRupees(s.grossAmount!.value)}
          note={s.amountWeight ? `${purchase.rateUnit === 'per_kg' ? formatKg(s.amountWeight, kg) : formatQtl(s.amountWeight, qtl)} × ${formatRate(purchase.rate)}${perUnit}` : undefined} />
        <p className="mt-2 mb-1 font-semibold">{t('bill.deductions')}</p>
        {s.farmerLines.filter((l) => !l.removed).map((l) => (
          <Line key={l.rule.id} label={pickName({ name_en: l.rule.nameEn, name_hi: l.rule.nameHi }, language)}
            note={chargeBasisText(l, t)} value={`− ${formatRupees(l.final)}`} />
        ))}
        <Line label={t('bill.totalDeductions')} value={`− ${formatRupees(s.farmerDeductionsTotal)}`} />
      </section>

      <section className="border-b-2 border-ink py-3">
        <Line strong large label={t('bill.netPayable')} value={formatRupees(s.netPayable!.value)} />
        {purchase.paidAmount.gt(0) && (
          <>
            <Line label={t('bill.paymentsApplied', { date: formatDate(today) })} value={`− ${formatRupees(purchase.paidAmount)}`} />
            <Line strong label={t('bill.balanceDue')} value={formatRupees(purchase.outstanding)} />
          </>
        )}
      </section>

      <footer className={cn('pt-10', receipt ? 'space-y-8' : 'flex justify-between gap-6')}>
        <Signature>{t('bill.farmerSignature')}</Signature>
        <Signature>{t('bill.firmSignature', { firm: firm.name })}</Signature>
      </footer>
      <p className="mt-6 text-[10px] text-ink-secondary">
        {t('bill.snapshotNote')} {t('bill.printed', { date: formatDate(today) })}
      </p>
    </article>
  )
}

/** Shared with the sale bill. */
export function Info({ label, children }: { label: string; children: ReactNode }) {
  return (
    <p>
      <span className="text-ink-secondary">{label}: </span>
      {children}
    </p>
  )
}

export function Line({ label, value, note, strong, large }: { label: string; value: string; note?: string; strong?: boolean; large?: boolean }) {
  return (
    <div className={cn('flex items-baseline justify-between gap-3 py-0.5', strong && 'font-semibold', large && 'text-base')}>
      <span>
        {label}
        {note && <span className="tabular block text-[0.85em] font-normal text-ink-secondary">{note}</span>}
      </span>
      <span className="tabular shrink-0 text-right">{value}</span>
    </div>
  )
}

export function Signature({ children }: { children: ReactNode }) {
  return <p className="min-w-48 border-t border-ink pt-1 text-center">{children}</p>
}
