import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { errorCode, errorText } from '@/services/api/errorText'
import { displayMobile, isValidMobile, normaliseMobile } from '@/utils/mobile'
import { OtpStep } from '@/features/auth/components/OtpStep'
import { PasswordInput } from '@/features/auth/components/PasswordInput'
import { account, type OtpSent } from '@/features/auth/session'

const MIN_PASSWORD = 8

/**
 * A new password, given the current one (docs/plan.md, My account). The user stays signed in on
 * this device; every other device is signed out.
 */
export function ChangePasswordDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [repeat, setRepeat] = useState('')
  const [tried, setTried] = useState(false)
  const [busy, setBusy] = useState(false)
  const [wrongCurrent, setWrongCurrent] = useState(false)
  const [error, setError] = useState<string>()

  const errors = {
    current: !current ? t('account.security.errors.currentRequired') : wrongCurrent ? t('errors.WRONG_PASSWORD') : undefined,
    next: !next ? t('auth.errors.passwordRequired') : next.length < MIN_PASSWORD ? t('auth.errors.passwordShort')
      : next === current ? t('account.security.errors.samePassword') : undefined,
    repeat: repeat !== next ? t('account.security.errors.repeatDifferent') : undefined,
  }

  const close = () => { if (!busy) onClose() }
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setTried(true)
    setError(undefined)
    if (busy || errors.next || errors.repeat || !current) return
    setBusy(true)
    try {
      const { saved } = await account.changePassword(current, next)
      toast.success(saved ? t('account.security.passwordChanged') : t('common.notSaved'))
      onClose()
    } catch (e) {
      if (errorCode(e) === 'WRONG_PASSWORD') setWrongCurrent(true)
      else setError(errorText(t, e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('account.security.changePassword')}
      description={t('account.security.passwordNote')}
      footer={<>
        <Button variant="secondary" disabled={busy} onClick={close}>{t('common.cancel')}</Button>
        <Button type="submit" form="change-password" loading={busy}>{t('account.security.savePassword')}</Button>
      </>}>
      <form id="change-password" onSubmit={submit} noValidate className="grid gap-4">
        <Field label={t('account.security.currentPassword')} required error={tried ? errors.current : undefined}>
          <PasswordInput value={current} onChange={(e) => { setCurrent(e.target.value); setWrongCurrent(false) }} autoComplete="current-password" autoFocus />
        </Field>
        <Field label={t('account.security.newPassword')} helper={t('auth.passwordHelper')} required error={tried ? errors.next : undefined}>
          <PasswordInput value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" />
        </Field>
        <Field label={t('account.security.repeatPassword')} required error={tried ? errors.repeat : undefined}>
          <PasswordInput value={repeat} onChange={(e) => setRepeat(e.target.value)} autoComplete="new-password" />
        </Field>
        {error && <p className="text-sm text-danger" role="alert">{error}</p>}
      </form>
    </Dialog>
  )
}

/**
 * A new sign-in number (docs/plan.md, My account): the new number and the password, then the code
 * sent to the new number. The number must not belong to another account.
 */
export function ChangeMobileDialog({ open, currentMobile, onClose }: { open: boolean; currentMobile: string; onClose: () => void }) {
  const { t } = useTranslation()
  const [mobile, setMobile] = useState('')
  const [password, setPassword] = useState('')
  const [tried, setTried] = useState(false)
  const [busy, setBusy] = useState(false)
  const [fieldError, setFieldError] = useState<{ mobile?: string; password?: string }>({})
  const [error, setError] = useState<string>()
  const [sent, setSent] = useState<OtpSent | null>(null)

  const target = normaliseMobile(mobile)
  const errors = {
    mobile: !mobile.trim() ? t('auth.errors.mobileRequired') : !isValidMobile(mobile) ? t('auth.errors.mobileInvalid')
      : target === currentMobile ? t('errors.SAME_MOBILE') : fieldError.mobile,
    password: !password ? t('auth.errors.passwordRequired') : fieldError.password,
  }

  const close = () => { if (!busy) onClose() }
  const send = async (e: FormEvent) => {
    e.preventDefault()
    setTried(true)
    setError(undefined)
    if (busy || errors.mobile || errors.password) return
    setBusy(true)
    try {
      setSent(await account.startMobileChange(target, password))
    } catch (e) {
      const code = errorCode(e)
      if (code === 'WRONG_PASSWORD') setFieldError({ password: t('errors.WRONG_PASSWORD') })
      else if (code === 'MOBILE_IN_USE' || code === 'SAME_MOBILE') setFieldError({ mobile: t(`errors.${code}`) })
      else setError(errorText(t, e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('account.security.changeMobile')}
      description={sent ? undefined : t('account.security.mobileNote', { mobile: displayMobile(currentMobile) })}
      footer={sent ? undefined : <>
        <Button variant="secondary" disabled={busy} onClick={close}>{t('common.cancel')}</Button>
        <Button type="submit" form="change-mobile" loading={busy}>{t('account.security.sendCode')}</Button>
      </>}>
      {sent ? (
        <OtpStep
          mobile={target}
          resendAfterSeconds={sent.resendAfterSeconds}
          submitLabel={t('account.security.confirmMobile')}
          resend={() => account.startMobileChange(target, password)}
          verify={async (code) => {
            const { saved } = await account.confirmMobileChange(target, code)
            toast.success(saved ? t('account.security.mobileChanged', { mobile: displayMobile(target) }) : t('common.notSaved'))
          }}
          onVerified={onClose}
          onChangeNumber={() => { setSent(null); setTried(false) }}
        />
      ) : (
        <form id="change-mobile" onSubmit={send} noValidate className="grid gap-4">
          <Field label={t('account.security.newMobile')} required error={tried ? errors.mobile : undefined}>
            <Input value={mobile} onChange={(e) => { setMobile(e.target.value); setFieldError({}) }} inputMode="tel"
              autoComplete="tel-national" placeholder="98xxx xxxxx" className="tabular" autoFocus />
          </Field>
          <Field label={t('account.security.yourPassword')} helper={t('account.security.yourPasswordHelper')} required
            error={tried ? errors.password : undefined}>
            <PasswordInput value={password} onChange={(e) => { setPassword(e.target.value); setFieldError({}) }} autoComplete="current-password" />
          </Field>
          {error && <p className="text-sm text-danger" role="alert">{error}</p>}
        </form>
      )}
    </Dialog>
  )
}
