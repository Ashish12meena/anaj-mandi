import { NavLink } from 'react-router'
import { useTranslation } from 'react-i18next'
import { PanelLeftClose, PanelLeftOpen, Wheat } from 'lucide-react'
import { Tooltip } from '@/components/ui/tooltip'
import { cn } from '@/utils/cn'
import { currentUser } from '@/mocks/data'
import { navGroups } from './nav'

/**
 * Guideline 3.2: grouped navigation, ~240px expanded / ~72px collapsed, sticky on desktop.
 * The same list is used inside the mobile drawer (`inDrawer`).
 */
export function Sidebar({ collapsed = false, onToggle, inDrawer = false, onNavigate }: {
  collapsed?: boolean
  onToggle?: () => void
  inDrawer?: boolean
  onNavigate?: () => void
}) {
  const { t } = useTranslation()
  const narrow = collapsed && !inDrawer
  const isOwner = currentUser.role === 'owner'

  return (
    <nav aria-label="Main" className={cn('flex h-full flex-col bg-surface', !inDrawer && 'border-r border-line')}>
      <div className={cn('flex h-16 shrink-0 items-center gap-2 border-b border-line', narrow ? 'justify-center px-2' : 'px-5')}>
        <span className="flex size-8 items-center justify-center rounded-md bg-primary text-white">
          <Wheat className="size-5" aria-hidden="true" />
        </span>
        {!narrow && <span className="text-base font-semibold text-ink">{t('app.name')}</span>}
      </div>

      <div className="flex-1 overflow-y-auto px-3 py-4">
        {navGroups.map((group) => {
          const items = group.items.filter((item) => !item.ownerOnly || isOwner)
          if (items.length === 0) return null
          return (
            <div key={group.key} className="mb-4 last:mb-0">
              {!narrow && (
                <p className="mb-1 px-2 text-xs font-medium tracking-wide text-ink-secondary uppercase">
                  {t(`nav.groups.${group.key}`)}
                </p>
              )}
              <ul className="space-y-0.5">
                {items.map((item) => {
                  const label = t(`nav.${item.key}`)
                  const link = (
                    <NavLink
                      to={item.path}
                      end={item.path === '/'}
                      onClick={onNavigate}
                      aria-label={narrow ? label : undefined}
                      className={({ isActive }) => cn(
                        'relative flex h-10 items-center gap-3 rounded-md text-sm',
                        narrow ? 'justify-center' : 'px-2.5',
                        isActive
                          ? 'bg-primary-subtle font-medium text-primary before:absolute before:inset-y-2 before:left-0 before:w-0.5 before:rounded-full before:bg-primary'
                          : 'text-ink hover:bg-surface-muted',
                      )}
                    >
                      <item.icon className="size-[18px] shrink-0" aria-hidden="true" />
                      {!narrow && <span className="truncate">{label}</span>}
                    </NavLink>
                  )
                  return <li key={item.key}>{narrow ? <Tooltip content={label}>{link}</Tooltip> : link}</li>
                })}
              </ul>
            </div>
          )
        })}
      </div>

      {onToggle && (
        <div className="border-t border-line p-3">
          <button
            type="button"
            onClick={onToggle}
            className={cn('flex h-9 w-full items-center gap-2 rounded-md text-sm text-ink-secondary hover:bg-surface-muted', narrow ? 'justify-center' : 'px-2.5')}
            aria-label={collapsed ? t('shell.expand') : t('shell.collapse')}
          >
            {collapsed ? <PanelLeftOpen className="size-4" aria-hidden="true" /> : <PanelLeftClose className="size-4" aria-hidden="true" />}
            {!narrow && t('shell.collapse')}
          </button>
        </div>
      )}
    </nav>
  )
}
