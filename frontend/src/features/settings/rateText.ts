import type { TFunction } from 'i18next'
import { formatNumber, formatRate } from '@/utils/format'

/** A rule's rate in words: "1% of gross amount", "₹5 per bag", "₹200 fixed". */
export function rateText(r: { basis: string; rate: string }, t: TFunction): string {
  return t(`mandis.basis.${r.basis}`, { rate: r.basis === 'percent' ? formatNumber(r.rate, 2).replace(/\.00$/, '') : formatRate(r.rate) })
}
