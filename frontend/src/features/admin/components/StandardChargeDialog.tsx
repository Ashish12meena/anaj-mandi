import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import type { AdminCharge } from '../adminMandis'

const BASES = ['per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed'] as const

/**
 * Add or change one standard charge of a supported mandi. It changes no firm: firms using the mandi
 * see "Updated standard charges available" once the changes are published, and each owner decides
 * whether to apply them from a date (PRD 5.1). Render with a key so each opening starts fresh.
 */
export function StandardChargeDialog({ editing, onClose }: { editing: { charge: AdminCharge | null; appliesTo: 'purchase' | 'sale' } | null; onClose: () => void }) {
  const { t } = useTranslation()
  const c = editing?.charge
  const appliesTo = editing?.appliesTo ?? 'purchase'
  const [v, setV] = useState(() => c
    ? { nameEn: c.nameEn, nameHi: c.nameHi ?? '', basis: c.basis as string, rate: c.rate, treatment: c.treatment as string, auto: c.autoApply ? 'yes' : 'no' }
    : { nameEn: '', nameHi: '', basis: 'per_quintal', rate: '', treatment: appliesTo === 'purchase' ? 'deduct_from_farmer' : 'deduct_from_invoice', auto: 'yes' })
  const [tried, setTried] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const rateOk = /^\d+(\.\d{1,4})?$/.test(v.rate.trim()) && Number(v.rate) > 0
  const errors = { nameEn: !v.nameEn.trim() ? t('mandis.nameRequired') : undefined, rate: !rateOk ? t('mandis.rateInvalid') : undefined }
  const treatments = appliesTo === 'purchase' ? ['deduct_from_farmer', 'firm_pays'] : ['deduct_from_invoice', 'firm_pays', 'other_party']

  return (
    <Dialog
      open={editing !== null}
      onOpenChange={(o) => !o && onClose()}
      className="sm:max-w-2xl"
      title={c ? t('admin.charge.editTitle', { name: c.nameEn }) : t(`admin.charge.addTitle.${appliesTo}`)}
      description={t('admin.charge.body')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (Object.values(errors).some(Boolean)) return; onClose(); toast(t('common.notSaved')) }}>{t('admin.charge.save')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('mandis.fields.nameEn')} required error={tried ? errors.nameEn : undefined}><Input value={v.nameEn} onChange={set('nameEn')} autoFocus /></Field>
        <Field label={t('mandis.fields.nameHi')} helper={t('mandis.fields.nameHiHelper')}><Input value={v.nameHi} onChange={set('nameHi')} lang="hi" /></Field>
        <Field label={t('mandis.columns.basis')} required>
          <Select value={v.basis} onChange={set('basis')}>{BASES.map((b) => <option key={b} value={b}>{t(`mandis.basisName.${b}`)}</option>)}</Select>
        </Field>
        <Field label={t('mandis.columns.rate')} required error={tried ? errors.rate : undefined}>
          <Input inputMode="decimal" unit={v.basis === 'percent' ? '%' : '₹'} value={v.rate} onChange={set('rate')} />
        </Field>
        <Field label={t('mandis.columns.treatment')} required>
          <Select value={v.treatment} onChange={set('treatment')}>{treatments.map((x) => <option key={x} value={x}>{t(`reports.treatments.${x}`)}</option>)}</Select>
        </Field>
        <Field label={t('mandis.columns.auto')}>
          <Select value={v.auto} onChange={set('auto')}><option value="yes">{t('mandis.autoYesLong')}</option><option value="no">{t('mandis.autoNoLong')}</option></Select>
        </Field>
      </div>
    </Dialog>
  )
}
