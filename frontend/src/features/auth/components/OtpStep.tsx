import { useEffect, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Info } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { USE_BACKEND } from '@/app/config'
import { DEMO_OTP } from '@/mocks/authStore'
import { errorCode, errorText } from '@/services/api/errorText'
import { displayMobile } from '@/utils/mobile'
import { auth, type OtpPurpose, type OtpSent } from '../session'

const MAX_WRONG_ATTEMPTS = 5

/**
 * Enter the 6-digit SMS code (PRD 4.1 OTP rules): resend after 30 s, at most 5 wrong attempts per
 * code, valid 10 minutes. The server enforces the rules; this screen counts down and explains.
 */
export function OtpStep({ mobile, purpose, resendAfterSeconds, submitLabel, verify, onVerified, onChangeNumber, resend: sendAgain }: {
  mobile: string
  /** Which kind of code `auth.resendOtp` asks for; not used when `resend` is given. */
  purpose?: OtpPurpose
  /** Sends the code again some other way (e.g. a mobile change, which needs the password again). */
  resend?: () => Promise<OtpSent>
  /** From the server's answer when the code was sent. */
  resendAfterSeconds: number
  submitLabel: string
  verify: (code: string) => Promise<void>
  onVerified: () => void
  onChangeNumber: () => void
}) {
  const { t } = useTranslation()
  const [code, setCode] = useState('')
  const [error, setError] = useState<string>()
  const [wrong, setWrong] = useState(0)
  const [locked, setLocked] = useState(false)
  const [seconds, setSeconds] = useState(resendAfterSeconds)
  const [checking, setChecking] = useState(false)
  const [resending, setResending] = useState(false)

  useEffect(() => {
    if (seconds <= 0) return
    const timer = setTimeout(() => setSeconds((s) => s - 1), 1000)
    return () => clearTimeout(timer)
  }, [seconds])

  const resend = async () => {
    setResending(true)
    try {
      const sent = sendAgain ? await sendAgain() : await auth.resendOtp(mobile, purpose ?? 'register')
      setSeconds(sent.resendAfterSeconds)
      setWrong(0)
      setLocked(false)
      setCode('')
      setError(undefined)
      toast.success(t('auth.otp.resent', { mobile: displayMobile(mobile) }))
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setResending(false)
    }
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (locked || checking) return
    if (!/^\d{6}$/.test(code)) { setError(t('auth.errors.otpLength')); return }
    setChecking(true)
    try {
      await verify(code)
      onVerified()
    } catch (e) {
      const c = errorCode(e)
      if (c === 'OTP_INVALID') {
        const next = wrong + 1
        setWrong(next)
        setError(t('auth.errors.otpWrong', { count: Math.max(MAX_WRONG_ATTEMPTS - next, 1) }))
      } else {
        if (c === 'OTP_TOO_MANY_ATTEMPTS' || c === 'OTP_EXPIRED') setLocked(true)
        setError(c === 'OTP_TOO_MANY_ATTEMPTS' ? t('auth.errors.otpLocked') : errorText(t, e))
      }
    } finally {
      setChecking(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-5">
      <p className="text-sm text-ink-secondary">
        {t('auth.otp.description', { mobile: displayMobile(mobile) })}{' '}
        <Button variant="link" className="text-sm" onClick={onChangeNumber}>{t('auth.otp.changeNumber')}</Button>
      </p>

      {/* Demo: the code is fixed. Local testing: no SMS is sent, the backend prints the code. */}
      {(!USE_BACKEND || import.meta.env.DEV) && (
        <p role="note" className="flex items-start gap-2 rounded-md bg-info-subtle px-3 py-2 text-sm text-info">
          <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
          {USE_BACKEND ? t('auth.otp.localHint') : t('auth.otp.demoHint', { code: DEMO_OTP })}
        </p>
      )}

      <Field label={t('auth.otp.code')} helper={t('auth.otp.helper')} error={error} required>
        <Input
          value={code}
          onChange={(e) => { setCode(e.target.value.replace(/\D/g, '').slice(0, 6)); setError(locked ? error : undefined) }}
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={6}
          autoFocus
          disabled={locked}
          className="tabular h-12 text-center text-xl tracking-[0.5em]"
        />
      </Field>

      <Button type="submit" loading={checking} disabled={locked} className="w-full">{submitLabel}</Button>

      <div className="text-center text-sm">
        {seconds > 0
          ? <span className="tabular text-ink-secondary">{t('auth.otp.resendIn', { seconds })}</span>
          : <Button variant="link" className="text-sm" onClick={resend} disabled={resending}>{t('auth.otp.resend')}</Button>}
      </div>
    </form>
  )
}
