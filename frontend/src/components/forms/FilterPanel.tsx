import { useId, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { ChevronDown, SlidersHorizontal, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { cn } from '@/utils/cn'

/**
 * A register's filter bar (guideline 5.5, docs/responsive.md).
 * - Tablet / desktop: every filter in a grid, exactly as before (`className` sets the grid columns).
 * - Phones: only the filters wrapped in <FilterPrimary> (usually search) stay visible; the rest open from a
 *   "Filters" button that shows how many are active. "Clear" resets them.
 */
export function FilterPanel({ className, activeCount, onClear, children }: {
  className?: string
  /** Number of active filters, shown on the phone "Filters" button. */
  activeCount: number
  onClear?: () => void
  children: ReactNode
}) {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const id = useId()

  return (
    <div className="border-b border-line p-4">
      <div
        id={id}
        className={cn(
          'grid gap-3',
          // Phones, closed: hide everything except the primary filters.
          !open && 'max-md:[&>*:not([data-filter-primary])]:hidden',
          className,
        )}
      >
        {children}
      </div>
      <div className="mt-3 flex items-center gap-2 md:hidden">
        <Button variant="secondary" size="sm" onClick={() => setOpen((o) => !o)} aria-expanded={open} aria-controls={id}>
          <SlidersHorizontal aria-hidden="true" />
          {open ? t('common.hideFilters') : t('common.filters')}
          {activeCount > 0 && (
            <span className="tabular rounded-full bg-primary px-1.5 text-xs font-semibold text-white">{activeCount}</span>
          )}
          <ChevronDown className={cn('transition-transform', open && 'rotate-180')} aria-hidden="true" />
        </Button>
        {activeCount > 0 && onClear && (
          <Button variant="ghost" size="sm" onClick={onClear}><X aria-hidden="true" />{t('common.clearFilters')}</Button>
        )}
      </div>
    </div>
  )
}

/** A filter that stays visible on phones (search, or the one filter people use most). */
export function FilterPrimary({ className, children }: { className?: string; children: ReactNode }) {
  return <div data-filter-primary="" className={className}>{children}</div>
}
