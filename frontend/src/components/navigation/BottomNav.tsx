import { NavLink, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { LayoutDashboard, Menu, ShoppingCart, Store, Tractor, type LucideIcon } from 'lucide-react'
import { useFirm } from '@/app/providers/FirmProvider'
import { useTyping } from '@/hooks/useTyping'
import { hidesBottomNav } from './nav'
import { cn } from '@/utils/cn'

/**
 * Phones only (< 768px): the four most-used destinations plus "Menu", which opens the full menu drawer
 * (docs/responsive.md §2). Not shown on entry screens (they have their own bottom bar and a Back link)
 * or while typing (the keyboard is open). A destination the person may not open is left out.
 */
const ITEMS: { key: string; to: string; icon: LucideIcon; end?: boolean }[] = [
  { key: 'home', to: '/', icon: LayoutDashboard, end: true },
  { key: 'purchases', to: '/purchases', icon: ShoppingCart },
  { key: 'sales', to: '/sales', icon: Store },
  { key: 'farmers', to: '/farmers', icon: Tractor },
]

export function BottomNav({ onOpenMenu }: { onOpenMenu: () => void }) {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const { canOpen } = useFirm()
  const typing = useTyping()
  if (hidesBottomNav(pathname) || typing) return null

  const item = 'flex min-w-0 flex-1 flex-col items-center justify-center gap-0.5 text-[11px] font-medium leading-tight'
  return (
    <nav
      aria-label={t('shell.bottomNav.label')}
      className="no-print fixed inset-x-0 bottom-0 z-30 border-t border-line bg-surface pb-[env(safe-area-inset-bottom)] md:hidden"
    >
      <div className="flex h-16">
        {ITEMS.filter((i) => canOpen(i.to)).map(({ key, to, icon: Icon, end }) => (
          <NavLink
            key={key}
            to={to}
            end={end}
            className={({ isActive }) => cn(item, isActive ? 'text-primary' : 'text-ink-secondary')}
          >
            {({ isActive }) => (
              <>
                <span className={cn('flex h-7 w-12 items-center justify-center rounded-full', isActive && 'bg-primary-subtle')}>
                  <Icon className="size-5" aria-hidden="true" />
                </span>
                <span className="max-w-full truncate">{t(`shell.bottomNav.${key}`)}</span>
              </>
            )}
          </NavLink>
        ))}
        <button type="button" onClick={onOpenMenu} className={cn(item, 'text-ink-secondary')}>
          <span className="flex h-7 w-12 items-center justify-center rounded-full"><Menu className="size-5" aria-hidden="true" /></span>
          <span>{t('shell.bottomNav.menu')}</span>
        </button>
      </div>
    </nav>
  )
}
