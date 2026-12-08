import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AlertTriangle } from 'lucide-react'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { useFarmers } from '@/mocks/farmerStore'
import { useClients } from '@/mocks/clientStore'
import { errorText } from '@/services/api/errorText'

type NewParty = { name: string; village: string; mobile: string }

/**
 * Add a farmer or client without leaving the current workflow (guideline 5.3). A mobile number
 * already used by another farmer OR client is a warning only, never a block (PRD 7.3).
 */
export function AddPartyDialog({ open, onOpenChange, title, addLabel, create, onAdded, initialName = '' }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  title: string
  addLabel: string
  /** May save to the server: the dialog waits, and shows a refusal without closing. */
  create: (input: NewParty) => { id: string; name: string } | Promise<{ id: string; name: string }>
  onAdded?: (party: { id: string; name: string }) => void
  initialName?: string
}) {
  const { t } = useTranslation()
  const everyone = [...useFarmers(), ...useClients()]
  const [name, setName] = useState(initialName)
  const [village, setVillage] = useState('')
  const [mobile, setMobile] = useState('')
  const [submitted, setSubmitted] = useState(false)

  const digits = mobile.replace(/\D/g, '')
  const duplicate = digits.length >= 10 ? everyone.find((p) => p.mobile.replace(/\D/g, '') === digits) : undefined
  const nameError = submitted && name.trim() === '' ? t('farmers.nameRequired') : undefined
  const reset = () => { setName(initialName); setVillage(''); setMobile(''); setSubmitted(false) }

  // The dialog stays mounted, so take the name typed in the picker each time it opens.
  const [wasOpen, setWasOpen] = useState(open)
  if (open !== wasOpen) {
    setWasOpen(open)
    if (open) setName(initialName)
  }

  const [saving, setSaving] = useState(false)
  const save = async () => {
    setSubmitted(true)
    if (name.trim() === '' || saving) return
    let party: { id: string; name: string }
    setSaving(true)
    try {
      party = await create({ name: name.trim(), village: village.trim(), mobile: mobile.trim() })
    } catch (error) {
      toast.error(errorText(t, error))
      return
    } finally {
      setSaving(false)
    }
    toast.success(t('farmers.added', { name: party.name }))
    onAdded?.(party)
    reset()
    onOpenChange(false)
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => { if (!o) reset(); onOpenChange(o) }}
      title={title}
      footer={
        <>
          <Button variant="secondary" onClick={() => onOpenChange(false)}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving}>{addLabel}</Button>
        </>
      }
    >
      <div className="grid gap-4">
        <Field label={t('farmers.name')} required error={nameError}>
          <Input value={name} onChange={(e) => setName(e.target.value)} autoFocus />
        </Field>
        <Field label={t('farmers.village')}>
          <Input value={village} onChange={(e) => setVillage(e.target.value)} />
        </Field>
        <Field label={t('farmers.mobile')} helper={t('farmers.mobileHelper')}>
          <Input value={mobile} onChange={(e) => setMobile(e.target.value)} inputMode="tel" />
        </Field>
        {duplicate && (
          <p role="status" className="flex items-start gap-2 rounded-md bg-warning-subtle px-3 py-2 text-sm text-warning-ink">
            <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
            {t('farmers.duplicateMobile', { name: duplicate.name })}
          </p>
        )}
      </div>
    </Dialog>
  )
}
