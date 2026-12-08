import { Navigate, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Loader2, LogOut, MapPinned, ShieldCheck, Sprout, Wheat } from 'lucide-react'
import { toast } from 'sonner'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { LanguageMenu } from '@/components/navigation/LanguageMenu'
import { cn } from '@/utils/cn'
import { adminAuth, useAdminSession } from './adminSession'

const LINKS = [
  { key: 'mandis', to: '/admin/mandis', icon: MapPinned },
  { key: 'crops', to: '/admin/crops', icon: Sprout },
] as const

/**
 * Platform admin area (PRD 4.8, docs/plan.md): the team that runs the app keeps the supported
 * mandis, their standard settings, the app default mandi and the system crops. Its own sign-in
 * and its own frame: no firm switcher and no firm menu, because the admin never sees firm data.
 */
export function AdminLayout() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const admin = useAdminSession()

  const signOut = async () => {
    await adminAuth.logOut().catch(() => undefined) // signed out on this device either way
    navigate('/admin/login', { replace: true })
    toast(t('auth.signedOut'))
  }

  return (
    <div className="flex min-h-screen flex-col bg-canvas">
      <header className="sticky top-0 z-30 border-b border-line bg-surface">
        <div className="flex h-16 items-center gap-3 px-4 lg:px-6">
          <span className="flex size-8 shrink-0 items-center justify-center rounded-md bg-primary text-white">
            <Wheat className="size-5" aria-hidden="true" />
          </span>
          <span className="min-w-0">
            <span className="block text-base font-semibold leading-tight text-ink">{t('app.name')}</span>
            <span className="flex items-center gap-1 text-xs font-medium text-primary"><ShieldCheck className="size-3" aria-hidden="true" />{t('admin.area')}</span>
          </span>
          <nav aria-label={t('admin.area')} className="ml-6 hidden items-center gap-1 md:flex">
            {LINKS.map((l) => <AdminLink key={l.key} name={l.key} to={l.to} icon={l.icon} />)}
          </nav>
          <div className="ml-auto flex items-center gap-2">
            <Badge tone="warning" className="hidden lg:inline-flex">{t('shell.designPreview')}</Badge>
            <LanguageMenu />
            {admin && <span className="hidden text-sm text-ink-secondary xl:inline">{admin.name}</span>}
            <Button variant="ghost" size="sm" onClick={signOut}><LogOut aria-hidden="true" /><span className="max-sm:sr-only">{t('shell.signOut')}</span></Button>
          </div>
        </div>
        {/* Phones and small tablets: the two links get their own row. */}
        <nav aria-label={t('admin.area')} className="flex gap-1 border-t border-line px-4 py-2 md:hidden">
          {LINKS.map((l) => <AdminLink key={l.key} name={l.key} to={l.to} icon={l.icon} />)}
        </nav>
      </header>
      <main className="flex-1 px-4 py-5 md:py-6 lg:px-6">
        <div className="mx-auto max-w-[1440px]">
          <Outlet />
        </div>
      </main>
    </div>
  )
}

function AdminLink({ name, to, icon: Icon }: { name: string; to: string; icon: typeof Sprout }) {
  const { t } = useTranslation()
  return (
    <NavLink to={to} className={({ isActive }) => cn('flex h-9 items-center gap-2 rounded-md px-3 text-sm',
      isActive ? 'bg-primary-subtle font-medium text-primary' : 'text-ink hover:bg-surface-muted')}>
      <Icon className="size-4" aria-hidden="true" />{t(`admin.nav.${name}`)}
    </NavLink>
  )
}

/** Admin pages need an admin session; a firm user's session does not count. */
export function RequireAdmin() {
  const admin = useAdminSession()
  const location = useLocation()
  if (admin === undefined) return <Checking />
  if (!admin) return <Navigate to="/admin/login" replace state={{ from: location.pathname + location.search }} />
  return <AdminLayout />
}

/** Admin sign-in: once signed in, go on to where the admin was heading. */
export function AdminGuestOnly() {
  const admin = useAdminSession()
  const location = useLocation()
  if (admin === undefined) return <Checking />
  if (admin) return <Navigate to={(location.state as { from?: string } | null)?.from ?? '/admin/mandis'} replace />
  return <Outlet />
}

/** Backend mode: asking the server who is signed in. */
function Checking() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-screen items-center justify-center bg-canvas" role="status">
      <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" />
      <span className="sr-only">{t('common.loading')}</span>
    </div>
  )
}
