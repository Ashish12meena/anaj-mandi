import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { usePageTitle } from '@/hooks/usePageTitle'
import { AlertTriangle, ShieldCheck } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { AuthCard } from '@/features/auth/AuthLayout'
import { PasswordInput } from '@/features/auth/components/PasswordInput'
import { USE_BACKEND } from '@/app/config'
import { ADMIN_DEMO_MOBILE, ADMIN_DEMO_PASSWORD } from '@/mocks/authStore'
import { errorText } from '@/services/api/errorText'
import { displayMobile, isValidMobile } from '@/utils/mobile'
import { adminAuth } from './adminSession'

/**
 * Platform admin sign-in: separate from firm users' log in (a firm account never opens the admin
 * area). Backend: the administrator's own mobile number and password. Demo: one sample admin
 * account, shown on the card.
 */
export function AdminLoginPage() {
  const { t } = useTranslation()
  usePageTitle(t('admin.login.title')) // the card's title carries an icon, so it cannot name the tab
  const [mobile, setMobile] = useState('')
  const [password, setPassword] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [formError, setFormError] = useState<string>()
  const [checking, setChecking] = useState(false)

  const mobileError = !submitted ? undefined
    : mobile.trim() === '' ? t('auth.errors.mobileRequired')
    : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid') : undefined
  const passwordError = submitted && password === '' ? t('auth.errors.passwordRequired') : undefined

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (mobile.trim() === '' || !isValidMobile(mobile) || password === '') return
    setChecking(true)
    adminAuth.logIn(mobile, password)
      .then(() => toast.success(t('admin.login.welcome')))
      .catch((error: unknown) => setFormError(errorText(t, error)))
      .finally(() => setChecking(false))
  }

  return (
    <AuthCard
      title={<span className="flex items-center gap-2"><ShieldCheck className="size-6 text-primary" aria-hidden="true" />{t('admin.login.title')}</span>}
      description={t('admin.login.description')}
    >
      {!USE_BACKEND && <div className="mb-6 rounded-lg border border-line bg-surface-muted p-4">
        <p className="text-sm font-medium text-ink">{t('admin.login.demoTitle')}</p>
        <dl className="tabular mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5 text-sm">
          <dt className="text-ink-secondary">{t('auth.mobile')}</dt><dd className="font-medium text-ink">{displayMobile(ADMIN_DEMO_MOBILE)}</dd>
          <dt className="text-ink-secondary">{t('auth.password')}</dt><dd className="font-medium text-ink">{ADMIN_DEMO_PASSWORD}</dd>
        </dl>
        <Button variant="secondary" size="sm" className="mt-3"
          onClick={() => { setMobile(displayMobile(ADMIN_DEMO_MOBILE).replace('+91 ', '')); setPassword(ADMIN_DEMO_PASSWORD); setFormError(undefined) }}>
          {t('auth.demo.fill')}
        </Button>
      </div>}

      <form onSubmit={submit} noValidate className="grid gap-5">
        {formError && (
          <p role="alert" className="flex items-start gap-2 rounded-md bg-danger-subtle px-3 py-2 text-sm text-danger">
            <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{formError}
          </p>
        )}
        <Field label={t('auth.mobile')} error={mobileError} required>
          <Input value={mobile} onChange={(e) => { setMobile(e.target.value); setFormError(undefined) }} inputMode="tel" autoComplete="username" autoFocus />
        </Field>
        <Field label={t('auth.password')} error={passwordError} required>
          <PasswordInput value={password} onChange={(e) => { setPassword(e.target.value); setFormError(undefined) }} autoComplete="current-password" />
        </Field>
        <Button type="submit" loading={checking} className="w-full">{t('admin.login.submit')}</Button>
      </form>
      <p className="mt-5 text-xs text-ink-secondary">{t('admin.login.note')}</p>
    </AuthCard>
  )
}
