import type { TFunction } from 'i18next'
import { pickName } from '@/i18n'
import { formatNumber, formatRate } from '@/utils/format'
import type { ExpenseCategoryOption, WeightRule } from './mandis'

/** A rule's rate in words: "1% of gross amount", "₹5 per bag", "₹200 fixed". */
export function rateText(r: { basis: string; rate: string }, t: TFunction): string {
  return t(`mandis.basis.${r.basis}`, { rate: r.basis === 'percent' ? formatNumber(r.rate, 2).replace(/\.00$/, '') : formatRate(r.rate) })
}

/** A weight deduction's value: "0.5 kg" or "0.2%". */
export function weightText(w: Pick<WeightRule, 'basis' | 'value'>, t: TFunction): string {
  return w.basis === 'percent_of_gross' ? `${w.value}%` : `${w.value} ${t('common.kg')}`
}

/** Seeded categories are translated from their key; the firm's own show their name. */
export function categoryName(c: ExpenseCategoryOption, t: TFunction, language: string): string {
  return c.systemKey ? t(`expenseCategory.${c.systemKey}`) : pickName(c, language)
}
