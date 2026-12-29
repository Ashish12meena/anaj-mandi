import { useId, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/forms/field'
import { errorCode, errorText } from '@/services/api/errorText'
import { displayMobile } from '@/utils/mobile'
import { dismissExpired, resumeSession, useSession, useSessionExpired } from '../session'
import { PasswordInput } from './PasswordInput'

/**
 * The server ended the session while a page was open. Logging in here keeps the page and everything
 * typed on it. Closing it keeps the page too; the next refused call opens it again.
 */
export function SessionExpiredDialog() {
  return useSessionExpired() ? <ExpiredForm /> : null
}

function ExpiredForm() {
  const { t } = useTranslation()
  const session = useSession()
  const formId = useId()
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string>()
  const [checking, setChecking] = useState(false)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (checking) return
    if (password === '') { setError(t('auth.errors.passwordRequired')); return }
    setChecking(true)
    setError(undefined)
    try {
      await resumeSession(password)
      toast.success(t('auth.expired.done'))
    } catch (failure) {
      const code = errorCode(failure)
      setError(code === 'INVALID_CREDENTIALS' ? t('auth.expired.wrongPassword')
        : code === 'LOGIN_BLOCKED' ? t('auth.errors.blocked')
        : errorText(t, failure))
      setChecking(false)
    }
  }

  return (
    <Dialog
      open
      onOpenChange={(open) => !open && !checking && dismissExpired()}
      title={t('auth.expired.title')}
      description={t('auth.expired.body')}
      footer={
        <>
          <Button variant="secondary" disabled={checking} onClick={dismissExpired}>{t('auth.expired.later')}</Button>
          <Button type="submit" form={formId} loading={checking}>{t('auth.login.submit')}</Button>
        </>
      }
    >
      <form id={formId} onSubmit={submit} noValidate className="grid gap-4">
        <p className="text-sm text-ink-secondary">
          {t('auth.mobile')}: <span className="tabular font-medium text-ink">{displayMobile(session?.mobile ?? '')}</span>
        </p>
        <Field label={t('auth.password')} error={error} required>
          <PasswordInput value={password} onChange={(e) => { setPassword(e.target.value); setError(undefined) }}
            autoComplete="current-password" autoFocus />
        </Field>
      </form>
    </Dialog>
  )
}
