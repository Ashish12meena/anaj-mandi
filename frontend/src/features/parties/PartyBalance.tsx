import type Decimal from 'decimal.js'
import { formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'

/**
 * A party balance always says WHICH WAY it runs, in words - never a bare minus sign
 * (PRD 7.4, 12.1). Positive and negative meanings differ for farmers and clients, so the
 * caller passes the wording.
 */
export type BalanceWords = { positive: string; negative: string; settled: string }

/** Renders nothing when the person may not see the balance (null). */
export function BalanceBanner({ balance, words }: { balance: Decimal | null; words: BalanceWords }) {
  if (!balance) return null
  const negative = balance.isNegative()
  return (
    <div className={cn('flex flex-wrap items-baseline justify-between gap-3 rounded-lg border px-5 py-4',
      negative ? 'border-info/30 bg-info-subtle' : 'border-line bg-surface')}>
      <span className="text-sm text-ink">{balance.isZero() ? words.settled : negative ? words.negative : words.positive}</span>
      {!balance.isZero() && (
        <span className={cn('tabular text-kpi font-semibold', negative ? 'text-info' : 'text-ink')}>{formatRupees(balance.abs())}</span>
      )}
    </div>
  )
}

export function BalanceCell({ value, words }: { value: Decimal | null; words: BalanceWords }) {
  if (!value) return <span aria-hidden="true">–</span>
  if (value.isZero()) return <span className="text-ink-secondary">{words.settled}</span>
  return (
    <span className="flex flex-col items-end">
      <span className={value.isNegative() ? 'font-semibold text-info' : 'font-semibold text-ink'}>{formatRupees(value.abs())}</span>
      <span className="text-[11px] font-normal text-ink-secondary">{value.isNegative() ? words.negative : words.positive}</span>
    </span>
  )
}

