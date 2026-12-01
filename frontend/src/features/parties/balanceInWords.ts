import type Decimal from 'decimal.js'
import { formatRupees } from '@/utils/format'
import type { BalanceWords } from './PartyBalance'

/** "₹12,000.00 (Advance from client)" or the settled word - for summaries and confirmations. */
export function balanceInWords(value: Decimal, words: BalanceWords): string {
  if (value.isZero()) return words.settled
  return `${formatRupees(value.abs())} (${value.isNegative() ? words.negative : words.positive})`
}
