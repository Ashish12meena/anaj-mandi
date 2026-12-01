import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { AuthCard } from './AuthLayout'
import { OtpStep } from './components/OtpStep'
import { PasswordInput } from './components/PasswordInput'
import { accountExists, DEMO_MOBILE, displayMobile, isValidMobile, normaliseMobile, resetPassword } from '@/mocks/authStore'

/** Forgotten password (PRD 4.1): OTP to the registered mobile → set a new password → log in. */
export function ForgotPasswordPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobile, setMobile] = useState((location.state as { mobile?: string } | null)?.mobile ?? '')
  const [password, setPassword] = useState('')
  const [step, setStep] = useState<'mobile' | 'verify' | 'password'>('mobile')
  const [submitted, setSubmitted] = useState(false)

  const mobileError = !submitted || step !== 'mobile' ? undefined
    : mobile.trim() === '' ? t('auth.errors.mobileRequired')
    : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid')
    : !accountExists(mobile) ? t('auth.errors.noAccount') : undefined
  const passwordError = !submitted || step !== 'password' ? undefined
    : password === '' ? t('auth.errors.passwordRequired')
    : password.length < 8 ? t('auth.errors.passwordShort') : undefined

  const back = <Link to="/login" className="inline-flex items-center gap-1 font-medium text-primary hover:underline"><ArrowLeft className="size-4" aria-hidden="true" />{t('auth.forgot.back')}</Link>

  const sendCode = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (mobile.trim() === '' || !isValidMobile(mobile) || !accountExists(mobile)) return
    setSubmitted(false)
    setStep('verify')
  }

  const save = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (password.length < 8) return
    resetPassword(mobile, password)
    toast.success(normaliseMobile(mobile) === DEMO_MOBILE ? t('auth.forgot.demoUnchanged') : t('auth.forgot.done'))
    navigate('/login', { state: { mobile } })
  }

  if (step === 'verify') {
    return (
      <AuthCard title={t('auth.otp.title')} footer={back}>
        <OtpStep mobile={mobile} submitLabel={t('auth.otp.verify')} onVerified={() => setStep('password')} onChangeNumber={() => setStep('mobile')} />
      </AuthCard>
    )
  }

  if (step === 'password') {
    return (
      <AuthCard title={t('auth.forgot.newTitle')} description={t('auth.forgot.newDescription', { mobile: displayMobile(mobile) })} footer={back}>
        <form onSubmit={save} noValidate className="grid gap-5">
          <Field label={t('auth.forgot.newPassword')} helper={t('auth.passwordHelper')} error={passwordError} required>
            <PasswordInput value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" autoFocus />
          </Field>
          <Button type="submit" className="w-full">{t('auth.forgot.save')}</Button>
        </form>
      </AuthCard>
    )
  }

  return (
    <AuthCard title={t('auth.forgot.title')} description={t('auth.forgot.description')} footer={back}>
      <form onSubmit={sendCode} noValidate className="grid gap-5">
        <Field label={t('auth.mobile')} helper={t('auth.mobileHelper')} error={mobileError} required>
          <Input value={mobile} onChange={(e) => setMobile(e.target.value)} inputMode="tel" autoComplete="tel-national" autoFocus />
        </Field>
        <Button type="submit" className="w-full">{t('auth.forgot.submit')}</Button>
      </form>
    </AuthCard>
  )
}
