import type { TFunction } from 'i18next'
import { formatNumber, formatRate, formatRupees } from '@/utils/format'
import type { ChargeLineResult } from '../calculation/purchaseCalculation'

/**
 * How a charge line was worked out, in the given language: "₹5 per bag × 100 bags",
 * "1% of ₹1,23,750.00". Shared by the calculation panel and the bill so they always agree.
 */
export function chargeBasisText(line: ChargeLineResult, t: TFunction): string {
  const r = line.rule
  if (r.oneOff) return t('oneOff.badge')
  const base = line.base
  const values = {
    rate: r.basis === 'percent' ? formatNumber(r.rate, 2).replace(/\.00$/, '') : formatRate(r.rate),
    base: !base ? '' : r.basis === 'per_quintal' ? formatNumber(base, 2) : r.basis === 'per_kg' ? formatNumber(base, 3)
      : r.basis === 'percent' ? formatRupees(base) : formatNumber(base, 0),
  }
  return t(`newPurchase.charges.basis.${r.basis}`, values)
}
