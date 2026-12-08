import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, BookOpenCheck, Calculator, Languages, UserRound, Warehouse, type LucideIcon } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { AuthCard } from './AuthLayout'
import { PasswordInput } from './components/PasswordInput'
import { USE_BACKEND } from '@/app/config'
import { DEMO_MOBILE, DEMO_PASSWORD } from '@/mocks/authStore'
import { errorCode, errorText } from '@/services/api/errorText'
import { displayMobile, isValidMobile } from '@/utils/mobile'
import { auth, useServerUnreachable } from './session'
import { storedBundle } from '@/features/purchase-calculator/settingsBundle'

const FEATURES: { key: string; icon: LucideIcon }[] = [
  { key: 'bills', icon: Calculator },
  { key: 'ledgers', icon: BookOpenCheck },
  { key: 'stock', icon: Warehouse },
  { key: 'language', icon: Languages },
]

/**
 * Log in with mobile number + password (PRD 4.1). The server blocks login for 15 minutes after 5
 * wrong passwords; this screen then says so and offers the password reset.
 */
export function LoginPage() {
  const { t } = useTranslation()
  const location = useLocation()
  const unreachable = useServerUnreachable()
  // "Try the demo" on the landing page arrives with { demo: true }: the demo account is filled in.
  const arrival = location.state as { mobile?: string; demo?: boolean } | null
  const withDemo = !USE_BACKEND && arrival?.demo
  const [mobile, setMobile] = useState(withDemo ? displayMobile(DEMO_MOBILE).replace('+91 ', '') : (arrival?.mobile ?? ''))
  const [password, setPassword] = useState(withDemo ? DEMO_PASSWORD : '')
  const [submitted, setSubmitted] = useState(false)
  const [blocked, setBlocked] = useState(false)
  const [formError, setFormError] = useState<string>()
  /** A firm has added this number and it has no password yet: first sign-in instead. */
  const [firstLogin, setFirstLogin] = useState(false)
  const [checking, setChecking] = useState(false)

  const mobileError = !submitted ? undefined
    : mobile.trim() === '' ? t('auth.errors.mobileRequired')
    : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid') : undefined
  const passwordError = submitted && password === '' ? t('auth.errors.passwordRequired') : undefined

  const fillDemo = () => {
    setMobile(displayMobile(DEMO_MOBILE).replace('+91 ', ''))
    setPassword(DEMO_PASSWORD)
    setFormError(undefined)
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (checking || blocked || mobile.trim() === '' || !isValidMobile(mobile) || password === '') return
    setChecking(true)
    try {
      await auth.logIn(mobile, password)
      toast.success(t('auth.login.welcome'))
      // GuestOnly takes the user on to the app (or to Create firm when they have none yet).
    } catch (error) {
      const code = errorCode(error)
      if (code === 'LOGIN_BLOCKED') setBlocked(true)
      setFirstLogin(code === 'FIRST_LOGIN_REQUIRED')
      setFormError(code === 'INVALID_CREDENTIALS' ? t('auth.errors.wrongLogin')
        : code === 'LOGIN_BLOCKED' ? t('auth.errors.blocked')
        : errorText(t, error))
      setChecking(false)
    }
  }

  return (
    <div className="grid w-full max-w-5xl items-center gap-10 lg:grid-cols-[minmax(0,1fr)_28rem]">
      <section className="hidden lg:block" aria-label={t('app.product')}>
        <h2 className="text-2xl font-semibold text-ink">{t('auth.tagline')}</h2>
        <ul className="mt-6 space-y-4">
          {FEATURES.map(({ key, icon: Icon }) => (
            <li key={key} className="flex items-start gap-3">
              <span className="flex size-9 shrink-0 items-center justify-center rounded-md bg-primary-subtle text-primary">
                <Icon className="size-4" aria-hidden="true" />
              </span>
              <span className="pt-1.5 text-sm text-ink">{t(`auth.features.${key}`)}</span>
            </li>
          ))}
        </ul>
      </section>

      <AuthCard
        className="mx-auto"
        title={t('auth.login.title')}
        description={t('auth.login.description')}
        footer={<div className="grid gap-1">
          <span>{t('auth.login.noAccount')} <Link to="/register" className="font-medium text-primary hover:underline">{t('auth.login.create')}</Link></span>
          <span>{t('auth.first.added')} <Link to="/first-login" state={{ mobile }} className="font-medium text-primary hover:underline">{t('auth.first.link')}</Link></span>
        </div>}
      >
        {unreachable && storedBundle() && (
          <div className="mb-6 flex items-start gap-3 rounded-lg border border-warning/40 bg-warning-subtle p-4 text-sm text-warning-ink">
            <Calculator className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
            <span>
              {t('calculator.offlineLogin')}{' '}
              <Link to="/purchase-calculator" className="font-medium underline">{t('calculator.openOffline')}</Link>
            </span>
          </div>
        )}
        {!USE_BACKEND && <div className="mb-6 rounded-lg border border-line bg-surface-muted p-4">
          <div className="flex items-start gap-3">
            <UserRound className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden="true" />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-ink">{t('auth.demo.title')}</p>
              <p className="mt-0.5 text-xs text-ink-secondary">{t('auth.demo.body')}</p>
              <dl className="tabular mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5 text-sm">
                <dt className="text-ink-secondary">{t('auth.mobile')}</dt><dd className="font-medium text-ink">{displayMobile(DEMO_MOBILE)}</dd>
                <dt className="text-ink-secondary">{t('auth.password')}</dt><dd className="font-medium text-ink">{DEMO_PASSWORD}</dd>
              </dl>
              <Button variant="secondary" size="sm" className="mt-3" onClick={fillDemo}>{t('auth.demo.fill')}</Button>
            </div>
          </div>
        </div>}

        <form onSubmit={submit} noValidate className="grid gap-5">
          {formError && (
            <p role="alert" className="flex items-start gap-2 rounded-md bg-danger-subtle px-3 py-2 text-sm text-danger">
              <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
              <span>
                {formError}
                {firstLogin && <> <Link to="/first-login" state={{ mobile }} className="font-medium underline">{t('auth.first.link')}</Link></>}
              </span>
            </p>
          )}
          <Field label={t('auth.mobile')} helper={t('auth.mobileHelper')} error={mobileError} required>
            {/* The block is per account: another number may be tried. */}
            <Input value={mobile} onChange={(e) => { setMobile(e.target.value); setBlocked(false); setFormError(undefined) }}
              inputMode="tel" autoComplete="tel-national" autoFocus />
          </Field>
          <Field label={t('auth.password')} error={passwordError} required>
            <PasswordInput value={password} onChange={(e) => { setPassword(e.target.value); setFormError(blocked ? formError : undefined) }}
              autoComplete="current-password" />
          </Field>
          <div className="-mt-2 text-right">
            <Link to="/forgot-password" state={{ mobile }} className="text-sm font-medium text-primary hover:underline">{t('auth.login.forgot')}</Link>
          </div>
          <Button type="submit" loading={checking} disabled={blocked} className="w-full">{t('auth.login.submit')}</Button>
        </form>
      </AuthCard>
    </div>
  )
}
