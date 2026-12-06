import { useState, type FormEvent } from 'react'
import { Link, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { errorCode, errorText } from '@/services/api/errorText'
import { isValidMobile } from '@/utils/mobile'
import { AuthCard } from './AuthLayout'
import { OtpStep } from './components/OtpStep'
import { PasswordInput } from './components/PasswordInput'
import { auth } from './session'

/**
 * First sign-in of someone a firm owner has added (PRD 4.1 "Adding staff"): their mobile number and
 * the password they choose → a code to that number → signed in, in the firm that added them. The
 * owner never sees or sets the password.
 */
export function FirstLoginPage() {
  const { t } = useTranslation()
  const location = useLocation()
  const [mobile, setMobile] = useState((location.state as { mobile?: string } | null)?.mobile ?? '')
  const [password, setPassword] = useState('')
  const [step, setStep] = useState<'details' | 'verify'>('details')
  const [submitted, setSubmitted] = useState(false)
  const [sending, setSending] = useState(false)
  const [resendAfter, setResendAfter] = useState(30)
  const [serverError, setServerError] = useState<{ code: string | undefined; text: string }>()

  const errors = {
    mobile: mobile.trim() === '' ? t('auth.errors.mobileRequired') : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid') : undefined,
    password: password.length < 8 ? (password === '' ? t('auth.errors.passwordRequired') : t('auth.errors.passwordShort')) : undefined,
  }
  const back = <Link to="/login" className="inline-flex items-center gap-1 font-medium text-primary hover:underline"><ArrowLeft className="size-4" aria-hidden="true" />{t('auth.forgot.back')}</Link>

  const sendCode = async (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    setServerError(undefined)
    if (sending || errors.mobile || errors.password) return
    setSending(true)
    try {
      const sent = await auth.startFirstLogin(mobile)
      setResendAfter(sent.resendAfterSeconds)
      setStep('verify')
    } catch (error) {
      const code = errorCode(error)
      setServerError({ code, text: code === 'NO_INVITE' ? t('auth.first.noInvite') : errorText(t, error) })
    } finally {
      setSending(false)
    }
  }

  if (step === 'verify') {
    return (
      <AuthCard title={t('auth.otp.title')} footer={back}>
        <OtpStep
          mobile={mobile}
          purpose="first"
          resendAfterSeconds={resendAfter}
          submitLabel={t('auth.first.finish')}
          verify={(code) => auth.completeFirstLogin(mobile, code, password)}
          onVerified={() => toast.success(t('auth.first.done'))}
          onChangeNumber={() => setStep('details')}
        />
      </AuthCard>
    )
  }

  return (
    <AuthCard title={t('auth.first.title')} description={t('auth.first.description')} footer={back}>
      <form onSubmit={sendCode} noValidate className="grid gap-5">
        {serverError && (
          <div role="alert" className="rounded-md bg-danger-subtle px-3 py-2 text-sm text-danger">
            {serverError.text}
            {serverError.code === 'MOBILE_ALREADY_REGISTERED' && (
              <> <Link to="/login" state={{ mobile }} className="font-medium underline">{t('auth.register.loginInstead')}</Link></>
            )}
          </div>
        )}
        <Field label={t('auth.mobile')} helper={t('auth.first.mobileHelper')} error={submitted ? errors.mobile : undefined} required>
          <Input value={mobile} onChange={(e) => { setMobile(e.target.value); setServerError(undefined) }} inputMode="tel"
            autoComplete="tel-national" autoFocus />
        </Field>
        <Field label={t('auth.first.password')} helper={t('auth.passwordHelper')} error={submitted ? errors.password : undefined} required>
          <PasswordInput value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
        </Field>
        <Button type="submit" loading={sending} className="w-full">{t('auth.first.submit')}</Button>
      </form>
    </AuthCard>
  )
}
