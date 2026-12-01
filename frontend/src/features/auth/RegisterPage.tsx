import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { AuthCard, SignUpSteps } from './AuthLayout'
import { OtpStep } from './components/OtpStep'
import { PasswordInput } from './components/PasswordInput'
import { accountExists, isValidMobile, register } from '@/mocks/authStore'

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Sign up (PRD 4.1): name, mobile, optional email, password → OTP to the mobile → account active.
 * Step 3 (create firm) follows on /create-firm.
 */
export function RegisterPage() {
  const { t } = useTranslation()
  const [v, setV] = useState({ name: '', mobile: '', email: '', password: '' })
  const [submitted, setSubmitted] = useState(false)
  const [step, setStep] = useState<'details' | 'verify'>('details')
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  const exists = isValidMobile(v.mobile) && accountExists(v.mobile)
  const errors = {
    name: v.name.trim() === '' ? t('auth.errors.nameRequired') : undefined,
    mobile: v.mobile.trim() === '' ? t('auth.errors.mobileRequired')
      : !isValidMobile(v.mobile) ? t('auth.errors.mobileInvalid')
      : exists ? t('auth.errors.exists') : undefined,
    email: v.email.trim() !== '' && !EMAIL.test(v.email.trim()) ? t('auth.errors.emailInvalid') : undefined,
    password: v.password.length < 8 ? (v.password === '' ? t('auth.errors.passwordRequired') : t('auth.errors.passwordShort')) : undefined,
  }
  const shown = (k: keyof typeof errors) => (submitted ? errors[k] : undefined)

  const sendCode = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (Object.values(errors).some(Boolean)) return
    setStep('verify')
  }

  const verified = () => {
    register({ name: v.name.trim(), mobile: v.mobile, email: v.email.trim(), password: v.password })
    toast.success(t('auth.register.verified'))
    // GuestOnly now sends the new owner on to /create-firm.
  }

  if (step === 'verify') {
    return (
      <AuthCard step={<SignUpSteps current={2} />} title={t('auth.otp.title')}>
        <OtpStep mobile={v.mobile} submitLabel={t('auth.otp.verify')} onVerified={verified} onChangeNumber={() => setStep('details')} />
      </AuthCard>
    )
  }

  return (
    <AuthCard
      step={<SignUpSteps current={1} />}
      title={t('auth.register.title')}
      description={t('auth.register.description')}
      footer={<>{t('auth.register.haveAccount')} <Link to="/login" className="font-medium text-primary hover:underline">{t('auth.register.login')}</Link></>}
    >
      <form onSubmit={sendCode} noValidate className="grid gap-5">
        <Field label={t('auth.register.name')} error={shown('name')} required>
          <Input value={v.name} onChange={set('name')} autoComplete="name" autoFocus />
        </Field>
        <div className="grid gap-1.5">
          <Field label={t('auth.mobile')} helper={t('auth.register.mobileHelper')} error={shown('mobile')} required>
            <Input value={v.mobile} onChange={set('mobile')} inputMode="tel" autoComplete="tel-national" />
          </Field>
          {submitted && exists && (
            <Link to="/login" state={{ mobile: v.mobile }} className="text-sm font-medium text-primary hover:underline">{t('auth.register.loginInstead')}</Link>
          )}
        </div>
        <Field label={t('auth.register.email')} helper={t('auth.register.emailHelper')} error={shown('email')}>
          <Input value={v.email} onChange={set('email')} type="email" autoComplete="email" />
        </Field>
        <Field label={t('auth.password')} helper={t('auth.passwordHelper')} error={shown('password')} required>
          <PasswordInput value={v.password} onChange={set('password')} autoComplete="new-password" />
        </Field>
        <Button type="submit" className="w-full">{t('auth.register.submit')}</Button>
      </form>
    </AuthCard>
  )
}
