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
import { errorCode, errorText } from '@/services/api/errorText'
import { isValidMobile } from '@/utils/mobile'
import type { Language } from '@/i18n'
import { auth } from './session'

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Sign up (PRD 4.1): name, mobile, optional email, password → OTP to the mobile → account active.
 * Step 3 (create firm) follows on /create-firm.
 */
export function RegisterPage() {
  const { t, i18n } = useTranslation()
  const [v, setV] = useState({ name: '', mobile: '', email: '', password: '' })
  const [submitted, setSubmitted] = useState(false)
  const [step, setStep] = useState<'details' | 'verify'>('details')
  const [sending, setSending] = useState(false)
  const [resendAfter, setResendAfter] = useState(30)
  const [formError, setFormError] = useState<string>()
  /** The server said this number already has an account (checked when the code is requested). */
  const [existsFor, setExistsFor] = useState<string>()
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => { setFormError(undefined); setV((s) => ({ ...s, [k]: e.target.value })) }

  const exists = existsFor !== undefined && existsFor === v.mobile
  const errors = {
    name: v.name.trim() === '' ? t('auth.errors.nameRequired') : undefined,
    mobile: v.mobile.trim() === '' ? t('auth.errors.mobileRequired')
      : !isValidMobile(v.mobile) ? t('auth.errors.mobileInvalid')
      : exists ? t('auth.errors.exists') : undefined,
    email: v.email.trim() !== '' && !EMAIL.test(v.email.trim()) ? t('auth.errors.emailInvalid') : undefined,
    password: v.password.length < 8 ? (v.password === '' ? t('auth.errors.passwordRequired') : t('auth.errors.passwordShort')) : undefined,
  }
  const shown = (k: keyof typeof errors) => (submitted ? errors[k] : undefined)

  const sendCode = async (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (sending || Object.values(errors).some(Boolean)) return
    setSending(true)
    try {
      const sent = await auth.startRegistration({
        name: v.name.trim(), mobile: v.mobile, email: v.email.trim(), password: v.password,
        language: (i18n.language.startsWith('hi') ? 'hi' : 'en') as Language,
      })
      setResendAfter(sent.resendAfterSeconds)
      setStep('verify')
    } catch (error) {
      if (errorCode(error) === 'MOBILE_ALREADY_REGISTERED') setExistsFor(v.mobile)
      else setFormError(errorText(t, error))
    } finally {
      setSending(false)
    }
  }

  const verified = () => {
    toast.success(t('auth.register.verified'))
    // The user is now signed in; GuestOnly sends the new owner on to /create-firm.
  }

  if (step === 'verify') {
    return (
      <AuthCard step={<SignUpSteps current={2} />} title={t('auth.otp.title')}>
        <OtpStep
          mobile={v.mobile}
          purpose="register"
          resendAfterSeconds={resendAfter}
          submitLabel={t('auth.otp.verify')}
          verify={(code) => auth.verifyRegistration(v.mobile, code)}
          onVerified={verified}
          onChangeNumber={() => setStep('details')}
        />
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
        {formError && <p role="alert" className="rounded-md bg-danger-subtle px-3 py-2 text-sm text-danger">{formError}</p>}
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
        <Button type="submit" loading={sending} className="w-full">{t('auth.register.submit')}</Button>
      </form>
    </AuthCard>
  )
}
