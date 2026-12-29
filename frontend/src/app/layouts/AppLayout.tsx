import { useEffect, useState, type CSSProperties } from 'react'
import { Outlet, useLocation } from 'react-router'
import * as RadixDialog from '@radix-ui/react-dialog'
import { useTranslation } from 'react-i18next'
import { Sidebar } from '@/components/navigation/Sidebar'
import { Topbar } from '@/components/navigation/Topbar'
import { BottomNav } from '@/components/navigation/BottomNav'
import { hidesBottomNav } from '@/components/navigation/nav'
import { FirmProvider, useFirm } from '@/app/providers/FirmProvider'
import { USE_BACKEND } from '@/app/config'
import { NavigationProgress } from '@/components/feedback/PageLoading'
import { OfflineBanner } from '@/components/feedback/OfflineBanner'
import { refreshAccess } from '@/features/auth/session'
import { SessionExpiredDialog } from '@/features/auth/components/SessionExpiredDialog'
import { NoPermissionPage } from '@/features/planned/PlannedPage'
import { clearCalculatorSettings, useSettingsBundle } from '@/features/purchase-calculator/settingsBundle'
import { cn } from '@/utils/cn'

const COLLAPSED_KEY = 'mandi.sidebar.collapsed'

function readCollapsed(): boolean {
  try {
    return localStorage.getItem(COLLAPSED_KEY) === 'true'
  } catch {
    return false
  }
}

/**
 * Guideline 3.1 / 10.2: desktop = sticky sidebar (collapsible) + top bar; below 1024px the
 * sidebar becomes a drawer. Phones also get a bottom bar for the most-used screens (docs/responsive.md).
 * Pages render in <main>.
 */
/**
 * PRD 9.10: while the app is open and online, the calculator settings on this device stay current.
 * Someone without the calculator permission does not keep them.
 */
function CalculatorSettingsSync() {
  const { firm, can } = useFirm()
  const allowed = can('purchase.calculator')
  useSettingsBundle(allowed ? firm.id : undefined)
  useEffect(() => { if (!allowed) clearCalculatorSettings(firm.id) }, [allowed, firm.id])
  return null
}

/** The page at this address, or "no permission" when the person's ticks do not include it. */
function GuardedPage() {
  const { canOpen } = useFirm()
  const { pathname } = useLocation()
  useEffect(() => refreshAccess(), [pathname])
  return canOpen(pathname) ? <Outlet /> : <NoPermissionPage />
}

export function AppLayout() {
  const { t } = useTranslation()
  const [collapsed, setCollapsed] = useState(readCollapsed)
  const [drawerOpen, setDrawerOpen] = useState(false)
  const { pathname } = useLocation()

  const toggle = () => {
    setCollapsed((c) => {
      try { localStorage.setItem(COLLAPSED_KEY, String(!c)) } catch { /* private mode */ }
      return !c
    })
  }

  return (
    <FirmProvider>
      <div className="flex min-h-screen bg-canvas" style={{ '--sidebar-width': collapsed ? '72px' : '240px' } as CSSProperties}>
        <aside className={cn('no-print sticky top-0 hidden h-screen shrink-0 lg:block', collapsed ? 'w-[72px]' : 'w-60')}>
          <Sidebar collapsed={collapsed} onToggle={toggle} />
        </aside>

        <RadixDialog.Root open={drawerOpen} onOpenChange={setDrawerOpen}>
          <RadixDialog.Portal>
            <RadixDialog.Overlay className="fixed inset-0 z-40 bg-ink/40 lg:hidden" />
            <RadixDialog.Content className="fixed inset-y-0 left-0 z-50 w-72 max-w-[85vw] shadow-float lg:hidden">
              <RadixDialog.Title className="sr-only">{t('shell.openMenu')}</RadixDialog.Title>
              <Sidebar inDrawer onNavigate={() => setDrawerOpen(false)} />
            </RadixDialog.Content>
          </RadixDialog.Portal>
        </RadixDialog.Root>

        <div className="flex min-w-0 flex-1 flex-col">
          <Topbar onOpenMenu={() => setDrawerOpen(true)} />
          {/* The calculator works offline and says so itself; the demo needs no connection. */}
          {USE_BACKEND && pathname !== '/purchase-calculator' && <OfflineBanner />}
          {/* Phones: room at the bottom for the bottom bar (or an entry screen's action bar). */}
          <main className={cn('flex-1 px-4 py-5 md:py-6 lg:px-6 print:p-0', hidesBottomNav(pathname) ? 'max-xl:pb-24' : 'max-md:pb-24')}>
            <div className="mx-auto max-w-[1440px]">
              <GuardedPage />
            </div>
          </main>
        </div>
        <BottomNav onOpenMenu={() => setDrawerOpen(true)} />
      </div>
      <NavigationProgress />
      <CalculatorSettingsSync />
      <SessionExpiredDialog />
    </FirmProvider>
  )
}
