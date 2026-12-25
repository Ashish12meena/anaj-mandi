import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'
import { Panel } from '@/components/ui/panel'
import { AREAS, areaOf, PERMISSIONS, requires, withTicks } from '@/features/auth/permissions'

/**
 * Every permission, grouped by area, with a count and "tick all" per area. Ticking one ticks the
 * "see" it needs; unticking a "see" unticks the rest that needs it.
 */
export function PermissionTicks({ ticks, onChange }: { ticks: ReadonlySet<string>; onChange: (ticks: Set<string>) => void }) {
  const { t } = useTranslation()
  return (
    <div className="grid items-start gap-4 lg:grid-cols-2">
      {AREAS.map((area) => {
        const keys = PERMISSIONS.filter((p) => areaOf(p) === area)
        const count = keys.filter((k) => ticks.has(k)).length
        const all = count === keys.length
        const name = t(`permissions.areas.${area}`)
        return (
          <Panel key={area}>
            <fieldset>
              <legend className="sr-only">{name}</legend>
              <div className="flex items-center justify-between gap-3 border-b border-line px-4 py-2.5">
                <p className="text-sm font-semibold text-ink" aria-hidden="true">{name}
                  <span className="ml-2 text-xs font-normal text-ink-secondary">{t('permissions.count', { count, total: keys.length })}</span>
                </p>
                <Button size="sm" variant="ghost" onClick={() => onChange(withTicks(ticks, keys, !all))}
                  aria-label={`${name}: ${t(all ? 'permissions.untickAll' : 'permissions.tickAll')}`}>
                  {t(all ? 'permissions.untickAll' : 'permissions.tickAll')}
                </Button>
              </div>
              {area === 'stock_receipt' && <p className="px-4 pt-2 text-xs text-ink-secondary">{t('permissions.receiptNote')}</p>}
              <ul className="px-2 py-1.5">
                {keys.map((k) => (
                  <li key={k}>
                    <label className="flex cursor-pointer items-start gap-3 rounded-md px-2 py-2 text-sm text-ink hover:bg-surface-muted">
                      <input type="checkbox" className="mt-0.5 size-4 shrink-0 accent-[var(--color-primary)]" checked={ticks.has(k)}
                        onChange={(e) => onChange(withTicks(ticks, [k], e.target.checked))} />
                      <span className={requires(k) === null && k.endsWith('.view') ? 'font-medium' : undefined}>{t(`permissions.items.${k}`)}</span>
                    </label>
                  </li>
                ))}
              </ul>
            </fieldset>
          </Panel>
        )
      })}
    </div>
  )
}

/** The save bar under the ticks: it stays in view, the list is long. */
export function TicksBar({ ticks, error, children }: { ticks: ReadonlySet<string>; error?: string; children: ReactNode }) {
  const { t } = useTranslation()
  const count = PERMISSIONS.filter((k) => ticks.has(k)).length
  return (
    <div className="sticky bottom-0 z-20 flex flex-wrap items-center justify-end gap-3 rounded-lg border border-line bg-surface px-5 py-3 shadow-float">
      <span className="mr-auto text-sm text-ink-secondary" aria-live="polite">{t('permissions.total', { count, total: PERMISSIONS.length })}</span>
      {error && <span className="text-sm text-danger" role="alert">{error}</span>}
      {children}
    </div>
  )
}
