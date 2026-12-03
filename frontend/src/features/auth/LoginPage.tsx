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
import { DEMO_MOBILE, DEMO_PASSWORD, displayMobile, isValidMobile, logIn } from '@/mocks/authStore'

const MAX_FAILED_LOGINS = 5

const FEATURES: { key: string; icon: LucideIcon }[] = [
  { key: 'bills', icon: Calculator },
  { key: 'ledgers', icon: BookOpenCheck },
  { key: 'stock', icon: Warehouse },
  { key: 'language', icon: Languages },
]

/** Log in with mobile number + password (PRD 4.1). Repeated failures are blocked for a while. */
export function LoginPage() {
  const { t } = useTranslation()
  const location = useLocation()
  // "Try the demo" on the landing page arrives with { demo: true }: the demo account is filled in.
  const arrival = location.state as { mobile?: string; demo?: boolean } | null
  const [mobile, setMobile] = useState(arrival?.demo ? displayMobile(DEMO_MOBILE).replace('+91 ', '') : (arrival?.mobile ?? ''))
  const [password, setPassword] = useState(arrival?.demo ? DEMO_PASSWORD : '')
  const [submitted, setSubmitted] = useState(false)
  const [failed, setFailed] = useState(0)
  const [formError, setFormError] = useState<string>()
  const [checking, setChecking] = useState(false)
  const blocked = failed >= MAX_FAILED_LOGINS

  const mobileError = !submitted ? undefined
    : mobile.trim() === '' ? t('auth.errors.mobileRequired')
    : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid') : undefined
  const passwordError = submitted && password === '' ? t('auth.errors.passwordRequired') : undefined

  const fillDemo = () => {
    setMobile(displayMobile(DEMO_MOBILE).replace('+91 ', ''))
    setPassword(DEMO_PASSWORD)
    setFormError(undefined)
  }

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (blocked || mobile.trim() === '' || !isValidMobile(mobile) || password === '') return
    setChecking(true)
    setTimeout(() => {
      setChecking(false)
      if (logIn(mobile, password)) {
        toast.success(t('auth.login.welcome'))
        return // GuestOnly takes the user on to the app
      }
      const next = failed + 1
      setFailed(next)
      setFormError(next >= MAX_FAILED_LOGINS ? t('auth.errors.blocked') : t('auth.errors.wrongLogin'))
    }, 400)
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
        footer={<>{t('auth.login.noAccount')} <Link to="/register" className="font-medium text-primary hover:underline">{t('auth.login.create')}</Link></>}
      >
        <div className="mb-6 rounded-lg border border-line bg-surface-muted p-4">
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
        </div>

        <form onSubmit={submit} noValidate className="grid gap-5">
          {formError && (
            <p role="alert" className="flex items-start gap-2 rounded-md bg-danger-subtle px-3 py-2 text-sm text-danger">
              <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
              {formError}
            </p>
          )}
          <Field label={t('auth.mobile')} helper={t('auth.mobileHelper')} error={mobileError} required>
            <Input value={mobile} onChange={(e) => { setMobile(e.target.value); setFormError(blocked ? formError : undefined) }}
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
