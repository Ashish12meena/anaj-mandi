import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import type { SupportedMandi } from '@/mocks/admin'

/**
 * Add a supported mandi, or edit its details (name, Hindi name, district, state). Its standard
 * settings are kept on the mandi's own page. Render with a key so each opening starts fresh.
 */
export function MandiDialog({ open, mandi, onClose }: { open: boolean; mandi: SupportedMandi | null; onClose: () => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState({ nameEn: mandi?.name_en ?? '', nameHi: mandi?.name_hi ?? '', district: mandi?.district ?? '', state: mandi?.state ?? '' })
  const [tried, setTried] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const errors = {
    nameEn: !v.nameEn.trim() ? t('admin.mandiForm.nameRequired') : undefined,
    district: !v.district.trim() ? t('admin.mandiForm.districtRequired') : undefined,
    state: !v.state.trim() ? t('admin.mandiForm.stateRequired') : undefined,
  }
  const save = () => {
    setTried(true)
    if (Object.values(errors).some(Boolean)) return
    onClose()
    toast(t('common.notSaved'))
  }
  return (
    <Dialog open={open} onOpenChange={(o) => !o && onClose()}
      title={mandi ? t('admin.mandiForm.editTitle', { name: mandi.name_en }) : t('admin.mandiForm.addTitle')}
      description={mandi ? undefined : t('admin.mandiForm.addBody')}
      footer={<><Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button><Button onClick={save}>{mandi ? t('admin.mandiForm.save') : t('admin.mandis.add')}</Button></>}>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('admin.mandiForm.nameEn')} required error={tried ? errors.nameEn : undefined}><Input value={v.nameEn} onChange={set('nameEn')} autoFocus /></Field>
        <Field label={t('admin.mandiForm.nameHi')} helper={t('admin.mandiForm.nameHiHelper')}><Input value={v.nameHi} onChange={set('nameHi')} lang="hi" /></Field>
        <Field label={t('admin.mandiForm.district')} required error={tried ? errors.district : undefined}><Input value={v.district} onChange={set('district')} /></Field>
        <Field label={t('admin.mandiForm.state')} required error={tried ? errors.state : undefined}><Input value={v.state} onChange={set('state')} /></Field>
      </div>
    </Dialog>
  )
}
