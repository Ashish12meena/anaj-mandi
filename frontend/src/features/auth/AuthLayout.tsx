import type { ReactNode } from 'react'
import { Link, Navigate, Outlet, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Loader2, Wheat } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { LanguageMenu } from '@/components/navigation/LanguageMenu'
import { AppLayout } from '@/app/layouts/AppLayout'
import { LandingPage } from '@/features/landing/LandingPage'
import { USE_BACKEND } from '@/app/config'
import { useServerUnreachable, useSession } from './session'
import { OfflineCalculatorPage } from '@/features/purchase-calculator/PurchaseCalculatorPage'
import { storedBundle } from '@/features/purchase-calculator/settingsBundle'
import { cn } from '@/utils/cn'

/** Page frame for log in, sign up, password reset and firm creation: brand, language, content. */
export function AuthLayout() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-screen flex-col bg-canvas">
      <header className="flex h-16 shrink-0 items-center gap-3 border-b border-line bg-surface px-4 lg:px-6">
        {/* Back to the home page (the landing page for visitors). */}
        <Link to="/" className="flex min-w-0 items-center gap-3 rounded-md">
          <span className="flex size-8 shrink-0 items-center justify-center rounded-md bg-primary text-white">
            <Wheat className="size-5" aria-hidden="true" />
          </span>
          <span className="min-w-0">
            <span className="block text-base font-semibold leading-tight text-ink">{t('app.name')}</span>
            <span className="hidden text-xs text-ink-secondary sm:block">{t('app.product')}</span>
          </span>
        </Link>
        <div className="ml-auto flex items-center gap-2">
          {!USE_BACKEND && <Badge tone="warning" className="hidden md:inline-flex">{t('shell.designPreview')}</Badge>}
          <LanguageMenu />
        </div>
      </header>
      <main className="flex flex-1 items-start justify-center px-4 py-8 sm:items-center lg:py-12">
        <Outlet />
      </main>
    </div>
  )
}

/** The white card that holds one sign-in form. */
export function AuthCard({ title, description, step, children, footer, className }: {
  title: ReactNode
  description?: ReactNode
  step?: ReactNode
  children: ReactNode
  footer?: ReactNode
  className?: string
}) {
  return (
    <div className={cn('w-full max-w-md', className)}>
      <div className="rounded-xl border border-line bg-surface p-6 sm:p-8">
        {step && <div className="mb-3">{step}</div>}
        <h1 className="text-2xl font-semibold text-ink">{title}</h1>
        {description && <p className="mt-1 text-sm text-ink-secondary">{description}</p>}
        <div className="mt-6">{children}</div>
      </div>
      {footer && <div className="mt-4 text-center text-sm text-ink-secondary">{footer}</div>}
    </div>
  )
}

/** Sign-up progress: 1 your details → 2 verify mobile → 3 create firm (PRD 24, steps 1-2). */
export function SignUpSteps({ current }: { current: 1 | 2 | 3 }) {
  const { t } = useTranslation()
  const steps = [t('auth.steps.details'), t('auth.steps.verify'), t('auth.steps.firm')]
  return (
    <div>
      <p className="text-xs font-medium text-ink-secondary">
        {t('auth.steps.stepOf', { step: current, total: 3 })} · {steps[current - 1]}
      </p>
      <ol className="mt-2 flex gap-1.5" aria-hidden="true">
        {steps.map((label, i) => (
          <li key={label} className={cn('h-1 flex-1 rounded-full', i < current ? 'bg-primary' : 'bg-line')} />
        ))}
      </ol>
    </div>
  )
}

type FromState = { from?: string } | null

/** While the server says who is signed in (backend mode, first load only). */
function Checking() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-screen items-center justify-center bg-canvas" role="status">
      <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
      <span className="sr-only">{t('common.loading')}</span>
    </div>
  )
}

/**
 * The main app: only when signed in, and only after a new account has created its firm.
 * A visitor who is not signed in sees the landing page at / and the log-in screen elsewhere.
 */
export function RequireAuth() {
  const session = useSession()
  const unreachable = useServerUnreachable()
  const location = useLocation()
  if (session === undefined) return <Checking />
  // PRD 9.10: no connection, but this device kept the calculator settings: the calculator still works.
  if (!session && unreachable && location.pathname === '/purchase-calculator' && storedBundle()) return <OfflineCalculator />
  if (!session && location.pathname === '/') return <LandingPage />
  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  if (session.isNew) return <Navigate to="/create-firm" replace />
  return <AppLayout />
}

/** The calculator without the app around it: nobody can be signed in while the server is out of reach. */
function OfflineCalculator() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-screen flex-col bg-canvas">
      <header className="flex h-16 shrink-0 items-center gap-3 border-b border-line bg-surface px-4 lg:px-6">
        <span className="flex size-8 shrink-0 items-center justify-center rounded-md bg-primary text-white">
          <Wheat className="size-5" aria-hidden="true" />
        </span>
        <span className="text-base font-semibold text-ink">{t('app.name')}</span>
        <div className="ml-auto flex items-center gap-2">
          <Link to="/login" className="text-sm font-medium text-primary hover:underline">{t('calculator.backToLogin')}</Link>
          <LanguageMenu />
        </div>
      </header>
      <main className="flex-1 px-4 py-5 md:py-6 lg:px-6">
        <div className="mx-auto max-w-[1440px]"><OfflineCalculatorPage /></div>
      </main>
    </div>
  )
}

/** Log in / sign up / reset: once signed in, go on to where the user was heading. */
export function GuestOnly() {
  const session = useSession()
  const location = useLocation()
  if (session === undefined) return <Checking />
  if (session) {
    const from = (location.state as FromState)?.from
    return <Navigate to={session.isNew ? '/create-firm' : (from ?? '/')} replace />
  }
  return <Outlet />
}

/** Create firm: right after sign-up only. */
export function NewAccountOnly() {
  const session = useSession()
  if (session === undefined) return <Checking />
  if (!session) return <Navigate to="/login" replace />
  if (!session.isNew) return <Navigate to="/" replace />
  return <Outlet />
}
