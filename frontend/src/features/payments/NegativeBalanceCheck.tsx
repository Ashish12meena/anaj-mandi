import { useTranslation } from 'react-i18next'
import { AlertTriangle } from 'lucide-react'
import type Decimal from 'decimal.js'
import { formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'

/**
 * PRD 13.4: an account may go below zero (e.g. an overdraft) only after the user confirms a
 * warning. Default: warn, allow. Renders nothing while the balance stays at or above zero.
 */
export function NegativeBalanceCheck({ accountName, after, checked, onChange, className }: {
  accountName: string
  after: Decimal
  checked: boolean
  onChange: (checked: boolean) => void
  className?: string
}) {
  const { t } = useTranslation()
  if (!after.isNegative()) return null
  return (
    <div role="alert" className={cn('space-y-2 rounded-md bg-warning-subtle px-4 py-3 text-sm text-warning-ink', className)}>
      <p className="flex items-start gap-2">
        <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
        {t('money.negativeWarning', { account: accountName, balance: formatRupees(after) })}
      </p>
      <label className="flex items-center gap-2 font-medium">
        <input type="checkbox" className="size-4 accent-[var(--color-primary)]" checked={checked} onChange={(e) => onChange(e.target.checked)} />
        {t('money.negativeConfirm', { account: accountName })}
      </label>
    </div>
  )
}
