import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AlertTriangle } from 'lucide-react'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { ApiError } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { isValidMobile, shortMobile } from '@/utils/mobile'
import { emptyFarmer, farmersApi, useSameMobile, type Farmer, type FarmerDetails } from '../farmers'

const EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/
type FieldName = 'name' | 'mobile' | 'email'

/**
 * Add a farmer, or change one's details (PRD 7.1). Only the name is required; village and mobile
 * are recommended. A number already saved for another farmer or client is a warning, never a
 * block (PRD 7.3: families share a phone).
 */
export function FarmerFormDialog({ firmId, open, onOpenChange, farmer, onSaved }: {
  firmId: string
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Edit this farmer; add a new one when absent. */
  farmer?: Farmer
  onSaved?: (farmer: Farmer) => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog open={open} onOpenChange={onOpenChange} className="sm:max-w-2xl"
      title={farmer ? t('farmers.form.editTitle', { name: farmer.name }) : t('farmers.newTitle')}
      description={farmer ? undefined : t('farmers.form.addBody')}>
      {open && <FarmerForm firmId={firmId} farmer={farmer} onClose={() => onOpenChange(false)} onSaved={onSaved} />}
    </Dialog>
  )
}

function FarmerForm({ firmId, farmer, onClose, onSaved }: { firmId: string; farmer?: Farmer; onClose: () => void; onSaved?: (farmer: Farmer) => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState<FarmerDetails>(() => (farmer ? pickDetails(farmer) : emptyFarmer))
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Partial<Record<FieldName | 'form', string>>>({})
  const same = useSameMobile(firmId, v.mobile, farmer?.id)

  const errors: Partial<Record<FieldName, string>> = {
    name: !v.name.trim() ? t('farmers.nameRequired') : undefined,
    mobile: v.mobile.trim() && !isValidMobile(v.mobile) ? t('farmers.form.mobileInvalid') : undefined,
    email: v.email.trim() && !EMAIL.test(v.email.trim()) ? t('farmers.form.emailInvalid') : undefined,
  }
  const shown = (f: FieldName) => (tried ? errors[f] : undefined) ?? server[f]
  const set = (field: keyof FarmerDetails) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [field]: e.target.value }))
    setServer({})
  }

  const save = async () => {
    setTried(true)
    if (saving || errors.name || errors.mobile || errors.email) return
    setSaving(true)
    try {
      const saved = farmer ? await farmersApi.update(firmId, farmer.id, v) : await farmersApi.create(firmId, v)
      toast.success(farmer ? t('farmers.form.saved', { name: saved.name }) : t('farmers.form.added', { name: saved.name }))
      onSaved?.(saved)
      onClose()
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (fields.length > 0) {
        setServer({
          name: fields.includes('name') ? t('farmers.nameRequired') : undefined,
          mobile: fields.includes('mobile') ? t('farmers.form.mobileInvalid') : undefined,
          email: fields.includes('email') ? t('farmers.form.emailInvalid') : undefined,
        })
      } else {
        setServer({ form: errorText(t, error) })
      }
      setSaving(false)
    }
  }

  const matches = same.data ?? []
  return (
    <form className="grid gap-4 sm:grid-cols-2" onSubmit={(e) => { e.preventDefault(); void save() }} noValidate>
      <Field label={t('farmers.name')} required error={shown('name')} className="sm:col-span-2">
        <Input value={v.name} maxLength={100} onChange={set('name')} autoFocus autoComplete="off" />
      </Field>
      <Field label={t('farmers.village')} helper={t('farmers.form.villageHelper')}>
        <Input value={v.village} maxLength={100} onChange={set('village')} autoComplete="off" />
      </Field>
      <Field label={t('farmers.mobile')} error={shown('mobile')} helper={t('farmers.mobileHelper')}>
        <Input value={v.mobile} maxLength={20} onChange={set('mobile')} inputMode="tel" placeholder="98xxx xxxxx" autoComplete="off" />
      </Field>

      {matches.length > 0 && (
        <div role="status" className="flex items-start gap-2 rounded-md bg-warning-subtle px-3 py-2 text-sm text-warning-ink sm:col-span-2">
          <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
          <div>
            <p>{t('farmers.form.sameMobile')}</p>
            <ul className="mt-1 list-disc pl-5">
              {matches.map((p) => (
                <li key={p.id}>
                  {p.name} · {t(`farmers.form.partyType.${p.type}`)}{p.village && ` · ${p.village}`}
                  {!p.isActive && ` · ${t('farmers.deactivatedBadge')}`}
                </li>
              ))}
            </ul>
            <p className="mt-1">{t('farmers.form.sameMobileAllowed')}</p>
          </div>
        </div>
      )}

      <Field label={t('farmers.form.district')}>
        <Input value={v.district} maxLength={100} onChange={set('district')} />
      </Field>
      <Field label={t('farmers.form.state')}>
        <Input value={v.state} maxLength={100} onChange={set('state')} />
      </Field>
      <Field label={t('farmers.form.address')} className="sm:col-span-2">
        <Input value={v.address} maxLength={300} onChange={set('address')} />
      </Field>
      <Field label={t('farmers.form.email')} error={shown('email')} helper={t('farmers.form.emailHelper')} className="sm:col-span-2">
        <Input value={v.email} maxLength={254} onChange={set('email')} type="email" inputMode="email" autoComplete="off" />
      </Field>
      <Field label={t('farmers.form.notes')} helper={t('farmers.form.notesHelper')} className="sm:col-span-2">
        <textarea value={v.notes} maxLength={1000} onChange={set('notes')} rows={2}
          className="w-full resize-y rounded-md border border-line bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-muted max-md:text-base" />
      </Field>

      {server.form && <p className="text-sm text-danger sm:col-span-2" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2 sm:col-span-2">
        <Button type="button" variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button type="submit" loading={saving}>{farmer ? t('farmers.form.save') : t('farmers.add')}</Button>
      </div>
    </form>
  )
}

function pickDetails(f: Farmer): FarmerDetails {
  const { name, mobile, email, village, address, district, state, notes } = f
  return { name, mobile: shortMobile(mobile), email, village, address, district, state, notes }
}
