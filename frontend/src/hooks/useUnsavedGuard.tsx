import { useEffect, useState } from 'react'
import { useBlocker, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { useFirm } from '@/app/providers/FirmProvider'

/**
 * Guideline 6.4: warn before unsaved entry is lost - in-app navigation, firm switch and
 * closing the browser tab. `leave(to, message)` is the deliberate exit after Save / Confirm.
 */
export function useUnsavedGuard(dirty: boolean) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { setUnsaved } = useFirm()
  const [leaving, setLeaving] = useState(false)
  const active = dirty && !leaving

  useEffect(() => { setUnsaved(active); return () => setUnsaved(false) }, [active, setUnsaved])
  useEffect(() => {
    if (!active) return
    const warn = (e: BeforeUnloadEvent) => { e.preventDefault() }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [active])
  const blocker = useBlocker(active)

  const leave = (to: string, message?: string) => {
    setLeaving(true)
    if (message) toast.success(message)
    setTimeout(() => navigate(to), 0)
  }

  const dialog = (
    <Dialog
      open={blocker.state === 'blocked'}
      onOpenChange={(o) => !o && blocker.reset?.()}
      title={t('common.unsavedTitle')}
      description={t('common.unsavedBody')}
      footer={
        <>
          <Button variant="secondary" onClick={() => blocker.reset?.()}>{t('common.stay')}</Button>
          <Button variant="destructive" onClick={() => blocker.proceed?.()}>{t('common.discard')}</Button>
        </>
      }
    />
  )

  return { leave, dialog }
}
