import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2 } from 'lucide-react'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { errorText } from '@/services/api/errorText'

/**
 * Cancelling a confirmed record (guideline 9.3, PRD 20.3): owner only, reason required, the
 * consequences spelled out in `description`. Never styled or worded as a delete.
 *
 * With `onConfirm` the cancel is saved: the dialog waits for it and shows a refusal in place. Without
 * it the screen is a design preview and says that nothing was saved.
 */
export function CancelRecordDialog({ open, onClose, title, description, confirmLabel, onConfirm }: {
  open: boolean
  onClose: () => void
  title: string
  description: string
  confirmLabel: string
  onConfirm?: (reason: string) => Promise<void>
}) {
  const { t } = useTranslation()
  const [reason, setReason] = useState('')
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const close = () => { setReason(''); setTried(false); setError(null); onClose() }

  async function confirm() {
    setTried(true)
    if (!reason.trim()) return
    if (!onConfirm) {
      close()
      toast(t('common.notSaved'))
      return
    }
    setSaving(true)
    setError(null)
    try {
      await onConfirm(reason.trim())
      close()
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && !saving && close()}
      title={title}
      description={description}
      footer={
        <>
          <Button variant="secondary" disabled={saving} onClick={close}>{t('common.back')}</Button>
          <Button variant="destructive" disabled={saving} onClick={() => void confirm()}>
            {saving && <Loader2 className="animate-spin" aria-hidden="true" />}{confirmLabel}
          </Button>
        </>
      }
    >
      <Field label={t('purchases.cancelReason')} helper={t('purchases.cancelReasonHelper')} required
        error={tried && !reason.trim() ? t('purchases.cancelReasonRequired') : undefined}>
        <Input value={reason} onChange={(e) => setReason(e.target.value)} autoFocus />
      </Field>
      {error && <p className="mt-3 text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
