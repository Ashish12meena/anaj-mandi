import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'

/**
 * Cancelling a confirmed record (guideline 9.3, PRD 20.3): owner only, reason required, the
 * consequences spelled out in `description`. Never styled or worded as a delete.
 */
export function CancelRecordDialog({ open, onClose, title, description, confirmLabel }: {
  open: boolean
  onClose: () => void
  title: string
  description: string
  confirmLabel: string
}) {
  const { t } = useTranslation()
  const [reason, setReason] = useState('')
  const [tried, setTried] = useState(false)
  const close = () => { setReason(''); setTried(false); onClose() }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={title}
      description={description}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.back')}</Button>
          <Button variant="destructive" onClick={() => {
            setTried(true)
            if (!reason.trim()) return
            close()
            toast(t('common.notSaved'))
          }}>{confirmLabel}</Button>
        </>
      }
    >
      <Field label={t('purchases.cancelReason')} helper={t('purchases.cancelReasonHelper')} required
        error={tried && !reason.trim() ? t('purchases.cancelReasonRequired') : undefined}>
        <Input value={reason} onChange={(e) => setReason(e.target.value)} autoFocus />
      </Field>
    </Dialog>
  )
}
