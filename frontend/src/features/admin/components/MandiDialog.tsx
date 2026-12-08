import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { ApiError, newActionKey } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { adminMandisApi, type AdminMandi } from '../adminMandis'

type Form = { nameEn: string; nameHi: string; district: string; state: string }

/**
 * Add a supported mandi, or edit its details (name, Hindi name, district, state). Its standard
 * settings are kept on the mandi's own page: after adding, the admin goes there. Render with a
 * key so each opening starts fresh.
 */
export function MandiDialog({ open, mandi, onClose }: { open: boolean; mandi: AdminMandi | null; onClose: () => void }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [v, setV] = useState<Form>({ nameEn: mandi?.name_en ?? '', nameHi: mandi?.name_hi ?? '', district: mandi?.district ?? '', state: mandi?.state ?? '' })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Partial<Record<keyof Form | 'form', string>>>({})
  const [actionKey] = useState(newActionKey) // one per dialog: a double tap adds one mandi

  const set = (k: keyof Form) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [k]: e.target.value }))
    setServer((s) => ({ ...s, [k]: undefined, nameEn: k === 'district' || k === 'state' ? undefined : s.nameEn, form: undefined }))
  }
  const errors = {
    nameEn: !v.nameEn.trim() ? t('admin.mandiForm.nameRequired') : undefined,
    district: !v.district.trim() ? t('admin.mandiForm.districtRequired') : undefined,
    state: !v.state.trim() ? t('admin.mandiForm.stateRequired') : undefined,
  }
  const shown = (k: keyof typeof errors) => (tried ? errors[k] : undefined) ?? server[k]

  const save = async () => {
    setTried(true)
    if (saving || Object.values(errors).some(Boolean)) return
    setSaving(true)
    try {
      if (mandi) {
        const saved = await adminMandisApi.update(mandi.id, v)
        toast.success(t('admin.mandiForm.saved', { name: saved.name_en }))
        onClose()
      } else {
        const saved = await adminMandisApi.create(v, actionKey)
        toast.success(t('admin.mandiForm.added', { name: saved.name_en }))
        onClose()
        navigate(`/admin/mandis/${saved.id}`)
      }
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (errorCode(error) === 'MANDI_NAME_TAKEN') setServer({ nameEn: errorText(t, error) })
      else if (fields.includes('nameEn')) setServer({ nameEn: t('admin.mandiForm.nameRequired') })
      else if (fields.includes('district')) setServer({ district: t('admin.mandiForm.districtRequired') })
      else if (fields.includes('state')) setServer({ state: t('admin.mandiForm.stateRequired') })
      else setServer({ form: errorText(t, error) })
      setSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && !saving && onClose()}
      title={mandi ? t('admin.mandiForm.editTitle', { name: mandi.name_en }) : t('admin.mandiForm.addTitle')}
      description={mandi ? undefined : t('admin.mandiForm.addBody')}
      footer={<><Button variant="secondary" disabled={saving} onClick={onClose}>{t('common.cancel')}</Button>
        <Button loading={saving} onClick={() => void save()}>{mandi ? t('admin.mandiForm.save') : t('admin.mandis.add')}</Button></>}>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('admin.mandiForm.nameEn')} required error={shown('nameEn')}><Input value={v.nameEn} onChange={set('nameEn')} maxLength={100} autoFocus /></Field>
        <Field label={t('admin.mandiForm.nameHi')} helper={t('admin.mandiForm.nameHiHelper')}><Input value={v.nameHi} onChange={set('nameHi')} maxLength={100} lang="hi" /></Field>
        <Field label={t('admin.mandiForm.district')} required error={shown('district')}><Input value={v.district} onChange={set('district')} maxLength={100} /></Field>
        <Field label={t('admin.mandiForm.state')} required error={shown('state')}><Input value={v.state} onChange={set('state')} maxLength={100} /></Field>
      </div>
      {server.form && <p className="mt-4 text-sm text-danger" role="alert">{server.form}</p>}
    </Dialog>
  )
}
