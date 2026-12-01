import { useEffect, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { ArrowDown } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { useTyping } from '@/hooks/useTyping'

/**
 * Entry screens below 1280px, where the calculation panel sits under the form (docs/responsive.md §4):
 * a bar fixed to the bottom shows the live result (e.g. net payable) and jumps to the full calculation, where
 * the user reviews and confirms. It hides while the calculation is on screen and while typing (keyboard open),
 * so it never covers a field or duplicates what is already visible. Confirming stays in the calculation panel:
 * the user always sees the itemised calculation before confirming (guideline 7).
 */
export function StickySummaryBar({ label, value, targetId }: { label: ReactNode; value: ReactNode; targetId: string }) {
  const { t } = useTranslation()
  const typing = useTyping()
  const [targetVisible, setTargetVisible] = useState(false)

  useEffect(() => {
    const target = document.getElementById(targetId)
    if (!target) return
    const observer = new IntersectionObserver(([entry]) => setTargetVisible(entry.isIntersecting), { threshold: 0.15 })
    observer.observe(target)
    return () => observer.disconnect()
  }, [targetId])

  if (typing || targetVisible) return null

  return (
    <div className="no-print fixed inset-x-0 bottom-0 z-30 border-t border-line bg-surface px-4 pt-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] shadow-float xl:hidden lg:left-[var(--sidebar-width,0px)]">
      <div className="mx-auto flex max-w-[1440px] items-center gap-3">
        <div className="min-w-0 flex-1">
          <p className="truncate text-xs text-ink-secondary">{label}</p>
          <p className="tabular truncate text-lg font-semibold text-primary">{value}</p>
        </div>
        <Button
          variant="secondary"
          onClick={() => document.getElementById(targetId)?.scrollIntoView({ behavior: 'smooth', block: 'start' })}
        >
          {t('common.viewCalculation')}<ArrowDown aria-hidden="true" />
        </Button>
      </div>
    </div>
  )
}
