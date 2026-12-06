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
import { emptyParty, useSameMobile, type Party, type PartyApi, type PartyDetails, type PartyKind } from './parties'

const EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/
type FieldName = 'name' | 'mobile' | 'email'
/** Texts that differ between farmers and clients live under `farmers.*` / `clients.*`; the rest under `parties.*`. */
const PREFIX: Record<PartyKind, 'farmers' | 'clients'> = { farmer: 'farmers', client: 'clients' }

/**
 * Add a farmer or client, or change one's details (PRD 7.1, 7.2). Only the name is required;
 * place and mobile are recommended. A number already saved for another farmer or client is a
 * warning, never a block (PRD 7.3: families share a phone).
 */
export function PartyFormDialog({ kind, api, firmId, open, onOpenChange, party, onSaved }: {
  kind: PartyKind
  api: PartyApi
  firmId: string
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Edit this one; add a new one when absent. */
  party?: Party
  onSaved?: (party: Party) => void
}) {
  const { t } = useTranslation()
  const p = PREFIX[kind]
  return (
    <Dialog open={open} onOpenChange={onOpenChange} className="sm:max-w-2xl"
      title={party ? t('parties.form.editTitle', { name: party.name }) : t(`${p}.newTitle`)}
      description={party ? undefined : t(`${p}.form.addBody`)}>
      {open && <PartyForm kind={kind} api={api} firmId={firmId} party={party} onClose={() => onOpenChange(false)} onSaved={onSaved} />}
    </Dialog>
  )
}

function PartyForm({ kind, api, firmId, party, onClose, onSaved }: {
  kind: PartyKind; api: PartyApi; firmId: string; party?: Party; onClose: () => void; onSaved?: (party: Party) => void
}) {
  const { t } = useTranslation()
  const p = PREFIX[kind]
  const [v, setV] = useState<PartyDetails>(() => (party ? pickDetails(party) : emptyParty))
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Partial<Record<FieldName | 'form', string>>>({})
  const same = useSameMobile(firmId, v.mobile, party?.id)

  const errors: Partial<Record<FieldName, string>> = {
    name: !v.name.trim() ? t(`${p}.nameRequired`) : undefined,
    mobile: v.mobile.trim() && !isValidMobile(v.mobile) ? t('parties.form.mobileInvalid') : undefined,
    email: v.email.trim() && !EMAIL.test(v.email.trim()) ? t('parties.form.emailInvalid') : undefined,
  }
  const shown = (f: FieldName) => (tried ? errors[f] : undefined) ?? server[f]
  const set = (field: keyof PartyDetails) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [field]: e.target.value }))
    setServer({})
  }

  const save = async () => {
    setTried(true)
    if (saving || errors.name || errors.mobile || errors.email) return
    setSaving(true)
    try {
      const saved = party ? await api.update(firmId, party.id, v) : await api.create(firmId, v)
      toast.success(party ? t('parties.form.saved', { name: saved.name }) : t('parties.form.added', { name: saved.name }))
      onSaved?.(saved)
      onClose()
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (fields.length > 0) {
        setServer({
          name: fields.includes('name') ? t(`${p}.nameRequired`) : undefined,
          mobile: fields.includes('mobile') ? t('parties.form.mobileInvalid') : undefined,
          email: fields.includes('email') ? t('parties.form.emailInvalid') : undefined,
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
      <Field label={t('parties.form.name')} required error={shown('name')} className="sm:col-span-2">
        <Input value={v.name} maxLength={100} onChange={set('name')} autoFocus autoComplete="off" />
      </Field>
      <Field label={t(`${p}.form.village`)} helper={t(`${p}.form.villageHelper`)}>
        <Input value={v.village} maxLength={100} onChange={set('village')} autoComplete="off" />
      </Field>
      <Field label={t('parties.form.mobile')} error={shown('mobile')} helper={t('parties.form.mobileHelper')}>
        <Input value={v.mobile} maxLength={20} onChange={set('mobile')} inputMode="tel" placeholder="98xxx xxxxx" autoComplete="off" />
      </Field>

      {matches.length > 0 && (
        <div role="status" className="flex items-start gap-2 rounded-md bg-warning-subtle px-3 py-2 text-sm text-warning-ink sm:col-span-2">
          <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
          <div>
            <p>{t('parties.form.sameMobile')}</p>
            <ul className="mt-1 list-disc pl-5">
              {matches.map((m) => (
                <li key={m.id}>
                  {m.name} · {t(`parties.type.${m.type}`)}{m.village && ` · ${m.village}`}
                  {!m.isActive && ` · ${t('parties.deactivated')}`}
                </li>
              ))}
            </ul>
            <p className="mt-1">{t('parties.form.sameMobileAllowed')}</p>
          </div>
        </div>
      )}

      <Field label={t('parties.form.district')}>
        <Input value={v.district} maxLength={100} onChange={set('district')} />
      </Field>
      <Field label={t('parties.form.state')}>
        <Input value={v.state} maxLength={100} onChange={set('state')} />
      </Field>
      <Field label={t('parties.form.address')} className="sm:col-span-2">
        <Input value={v.address} maxLength={300} onChange={set('address')} />
      </Field>
      <Field label={t('parties.form.email')} error={shown('email')} helper={t('parties.form.emailHelper')} className="sm:col-span-2">
        <Input value={v.email} maxLength={254} onChange={set('email')} type="email" inputMode="email" autoComplete="off" />
      </Field>
      <Field label={t('parties.form.notes')} helper={t(`${p}.form.notesHelper`)} className="sm:col-span-2">
        <textarea value={v.notes} maxLength={1000} onChange={set('notes')} rows={2}
          className="w-full resize-y rounded-md border border-line bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-muted max-md:text-base" />
      </Field>

      {server.form && <p className="text-sm text-danger sm:col-span-2" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2 sm:col-span-2">
        <Button type="button" variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button type="submit" loading={saving}>{party ? t('parties.form.save') : t(`${p}.add`)}</Button>
      </div>
    </form>
  )
}

function pickDetails(x: Party): PartyDetails {
  const { name, mobile, email, village, address, district, state, notes } = x
  return { name, mobile: shortMobile(mobile), email, village, address, district, state, notes }
}
