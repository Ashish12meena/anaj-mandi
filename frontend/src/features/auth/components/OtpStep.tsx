import { useEffect, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Info } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { DEMO_OTP, displayMobile } from '@/mocks/authStore'

const RESEND_AFTER_SECONDS = 30
const MAX_WRONG_ATTEMPTS = 5

/**
 * Enter the 6-digit SMS code (PRD 4.1 OTP rules): resend after 30 s, at most 5 wrong attempts per
 * code. Design preview: no SMS is sent and the code is always DEMO_OTP.
 */
export function OtpStep({ mobile, submitLabel, onVerified, onChangeNumber }: {
  mobile: string
  submitLabel: string
  onVerified: () => void
  onChangeNumber: () => void
}) {
  const { t } = useTranslation()
  const [code, setCode] = useState('')
  const [error, setError] = useState<string>()
  const [wrong, setWrong] = useState(0)
  const [seconds, setSeconds] = useState(RESEND_AFTER_SECONDS)
  const [checking, setChecking] = useState(false)
  const locked = wrong >= MAX_WRONG_ATTEMPTS

  useEffect(() => {
    if (seconds <= 0) return
    const timer = setTimeout(() => setSeconds((s) => s - 1), 1000)
    return () => clearTimeout(timer)
  }, [seconds])

  const resend = () => {
    setSeconds(RESEND_AFTER_SECONDS)
    setWrong(0)
    setCode('')
    setError(undefined)
    toast.success(t('auth.otp.resent', { mobile: displayMobile(mobile) }))
  }

  const verify = (e: FormEvent) => {
    e.preventDefault()
    if (locked) return
    if (!/^\d{6}$/.test(code)) { setError(t('auth.errors.otpLength')); return }
    setChecking(true)
    // A short pause so the preview feels like a real check.
    setTimeout(() => {
      setChecking(false)
      if (code === DEMO_OTP) { onVerified(); return }
      const next = wrong + 1
      setWrong(next)
      setError(next >= MAX_WRONG_ATTEMPTS ? t('auth.errors.otpLocked') : t('auth.errors.otpWrong', { count: MAX_WRONG_ATTEMPTS - next }))
    }, 400)
  }

  return (
    <form onSubmit={verify} noValidate className="grid gap-5">
      <p className="text-sm text-ink-secondary">
        {t('auth.otp.description', { mobile: displayMobile(mobile) })}{' '}
        <Button variant="link" className="text-sm" onClick={onChangeNumber}>{t('auth.otp.changeNumber')}</Button>
      </p>

      <p role="note" className="flex items-start gap-2 rounded-md bg-info-subtle px-3 py-2 text-sm text-info">
        <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
        {t('auth.otp.demoHint', { code: DEMO_OTP })}
      </p>

      <Field label={t('auth.otp.code')} helper={t('auth.otp.helper')} error={error} required>
        <Input
          value={code}
          onChange={(e) => { setCode(e.target.value.replace(/\D/g, '').slice(0, 6)); setError(undefined) }}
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
          : <Button variant="link" className="text-sm" onClick={resend}>{t('auth.otp.resend')}</Button>}
      </div>
    </form>
  )
}
