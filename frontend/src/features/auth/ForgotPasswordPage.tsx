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
import { USE_BACKEND } from '@/app/config'
import { DEMO_MOBILE } from '@/mocks/authStore'
import { errorCode, errorText } from '@/services/api/errorText'
import { displayMobile, isValidMobile, normaliseMobile } from '@/utils/mobile'
import { auth } from './session'

/**
 * Forgotten password (PRD 4.1): OTP to the registered mobile → set a new password → log in.
 * The server remembers the verified code in this browser's session for 10 minutes, and the new
 * password logs out every other device.
 */
export function ForgotPasswordPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobile, setMobile] = useState((location.state as { mobile?: string } | null)?.mobile ?? '')
  const [password, setPassword] = useState('')
  const [step, setStep] = useState<'mobile' | 'verify' | 'password'>('mobile')
  const [submitted, setSubmitted] = useState(false)
  const [busy, setBusy] = useState(false)
  const [resendAfter, setResendAfter] = useState(30)
  const [serverError, setServerError] = useState<string>()

  const mobileError = !submitted || step !== 'mobile' ? undefined
    : mobile.trim() === '' ? t('auth.errors.mobileRequired')
    : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid') : serverError
  const passwordError = !submitted || step !== 'password' ? undefined
    : password === '' ? t('auth.errors.passwordRequired')
    : password.length < 8 ? t('auth.errors.passwordShort') : undefined

  const back = <Link to="/login" className="inline-flex items-center gap-1 font-medium text-primary hover:underline"><ArrowLeft className="size-4" aria-hidden="true" />{t('auth.forgot.back')}</Link>

  const sendCode = async (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    setServerError(undefined)
    if (busy || mobile.trim() === '' || !isValidMobile(mobile)) return
    setBusy(true)
    try {
      const sent = await auth.requestPasswordReset(mobile)
      setResendAfter(sent.resendAfterSeconds)
      setSubmitted(false)
      setStep('verify')
    } catch (error) {
      setServerError(errorCode(error) === 'USER_NOT_FOUND' ? t('auth.errors.noAccount') : errorText(t, error))
    } finally {
      setBusy(false)
    }
  }

  const save = async (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    setServerError(undefined)
    if (busy || password.length < 8) return
    setBusy(true)
    try {
      await auth.completePasswordReset(mobile, password)
      const demoUnchanged = !USE_BACKEND && normaliseMobile(mobile) === DEMO_MOBILE
      toast.success(demoUnchanged ? t('auth.forgot.demoUnchanged') : t('auth.forgot.done'))
      navigate('/login', { state: { mobile } })
    } catch (error) {
      if (errorCode(error) === 'PASSWORD_RESET_NOT_VERIFIED') {
        // Took longer than 10 minutes: ask for a new code.
        toast.error(errorText(t, error))
        setSubmitted(false)
        setStep('mobile')
      } else {
        setServerError(errorText(t, error))
      }
    } finally {
      setBusy(false)
    }
  }

  if (step === 'verify') {
    return (
      <AuthCard title={t('auth.otp.title')} footer={back}>
        <OtpStep
          mobile={mobile}
          purpose="reset"
          resendAfterSeconds={resendAfter}
          submitLabel={t('auth.otp.verify')}
          verify={(code) => auth.verifyPasswordReset(mobile, code)}
          onVerified={() => setStep('password')}
          onChangeNumber={() => setStep('mobile')}
        />
      </AuthCard>
    )
  }

  if (step === 'password') {
    return (
      <AuthCard title={t('auth.forgot.newTitle')} description={t('auth.forgot.newDescription', { mobile: displayMobile(mobile) })} footer={back}>
        <form onSubmit={save} noValidate className="grid gap-5">
          <Field label={t('auth.forgot.newPassword')} helper={t('auth.passwordHelper')} error={passwordError ?? serverError} required>
            <PasswordInput value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" autoFocus />
          </Field>
          <Button type="submit" loading={busy} className="w-full">{t('auth.forgot.save')}</Button>
        </form>
      </AuthCard>
    )
  }

  return (
    <AuthCard title={t('auth.forgot.title')} description={t('auth.forgot.description')} footer={back}>
      <form onSubmit={sendCode} noValidate className="grid gap-5">
        <Field label={t('auth.mobile')} helper={t('auth.mobileHelper')} error={mobileError} required>
          <Input value={mobile} onChange={(e) => { setMobile(e.target.value); setServerError(undefined) }} inputMode="tel" autoComplete="tel-national" autoFocus />
        </Field>
        <Button type="submit" loading={busy} className="w-full">{t('auth.forgot.submit')}</Button>
      </form>
    </AuthCard>
  )
}
