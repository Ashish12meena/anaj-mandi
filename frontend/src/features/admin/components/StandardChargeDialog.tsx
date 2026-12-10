import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { ApiError, newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import type { ChargeBasis, ChargeTreatment } from '@/features/purchases/calculation/purchaseCalculation'
import { adminMandisApi, type AdminCharge } from '../adminMandis'
import { useSystemCrops } from '../systemCrops'

const BASES: ChargeBasis[] = ['per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed']
const TREATMENTS: Record<'purchase' | 'sale', ChargeTreatment[]> = {
  purchase: ['deduct_from_farmer', 'firm_pays'],
  sale: ['deduct_from_invoice', 'firm_pays', 'other_party'],
}
const EXPENSE_CATEGORY_KEYS = ['labour', 'transport', 'loading', 'mandi_fee', 'weighment', 'bags', 'rent', 'salary', 'electricity', 'misc'] as const

export type EditingCharge = { charge: AdminCharge | null; appliesTo: 'purchase' | 'sale' }

/**
 * Add or change one standard charge of a supported mandi. It changes no firm: firms using the mandi
 * see "Updated standard charges available" once the changes are published, and each owner decides
 * whether to apply them from a date (PRD 5.1). Render with a key so each opening starts fresh.
 */
export function StandardChargeDialog({ mandiId, editing, onClose }: { mandiId: string; editing: EditingCharge | null; onClose: () => void }) {
  const { t } = useTranslation()
  const c = editing?.charge
  const appliesTo = editing?.appliesTo ?? 'purchase'
  return (
    <Dialog
      open={editing !== null}
      onOpenChange={(o) => !o && onClose()}
      className="sm:max-w-2xl"
      title={c ? t('admin.charge.editTitle', { name: c.nameEn }) : t(`admin.charge.addTitle.${appliesTo}`)}
      description={t('admin.charge.body')}
    >
      {editing && <ChargeForm mandiId={mandiId} charge={c ?? null} appliesTo={appliesTo} onClose={onClose} />}
    </Dialog>
  )
}

function ChargeForm({ mandiId, charge: c, appliesTo, onClose }: {
  mandiId: string; charge: AdminCharge | null; appliesTo: 'purchase' | 'sale'; onClose: () => void
}) {
  const { t, i18n } = useTranslation()
  const crops = useSystemCrops()
  const [key] = useState(newActionKey)
  const [v, setV] = useState(() => ({
    nameEn: c?.nameEn ?? '', nameHi: c?.nameHi ?? '', crop: c?.crop?.id ?? '', basis: c?.basis ?? ('per_quintal' as ChargeBasis),
    rate: c?.rate ?? '', treatment: c?.treatment ?? TREATMENTS[appliesTo][0], category: c?.expenseCategoryKey ?? 'misc',
    auto: c ? c.autoApply : true,
  }))
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string | undefined>>({})
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [k]: k === 'auto' ? e.target.value === 'yes' : e.target.value }))
    setServer({})
  }
  const rateOk = /^\d+(\.\d{1,4})?$/.test(v.rate.trim()) && (v.basis !== 'percent' || Number(v.rate) <= 100)
  const errors = {
    nameEn: !v.nameEn.trim() ? t('mandis.nameRequired') : undefined,
    rate: !rateOk ? t('mandis.rateInvalid') : undefined,
  }
  const cropOptions = (crops.data ?? []).filter((x) => x.active || x.id === c?.crop?.id)

  const save = async () => {
    setTried(true)
    if (saving || Object.values(errors).some(Boolean)) return
    setSaving(true)
    try {
      await adminMandisApi.saveCharge(mandiId, c?.id ?? null, {
        appliesTo, cropId: v.crop || null, nameEn: v.nameEn, nameHi: v.nameHi, basis: v.basis, rate: v.rate,
        treatment: v.treatment, expenseCategoryKey: v.treatment === 'firm_pays' ? v.category : null, autoApply: v.auto,
      }, key)
      toast.success(t('admin.standard.saved'))
      onClose()
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (fields.includes('rate')) setServer({ rate: t('mandis.rateInvalid') })
      else if (fields.includes('nameEn')) setServer({ nameEn: t('mandis.nameRequired') })
      else if (fields.includes('expenseCategoryKey')) setServer({ category: t('mandis.categoryRequired') })
      else if (fields.includes('treatment')) setServer({ form: t('mandis.treatmentInvalid') })
      else setServer({ form: errorText(t, error) })
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Field label={t('mandis.fields.nameEn')} required error={(tried ? errors.nameEn : undefined) ?? server.nameEn}>
        <Input value={v.nameEn} onChange={set('nameEn')} maxLength={100} autoFocus={!c} />
      </Field>
      <Field label={t('mandis.fields.nameHi')} helper={t('mandis.fields.nameHiHelper')}>
        <Input value={v.nameHi} onChange={set('nameHi')} maxLength={100} lang="hi" />
      </Field>
      <Field label={t('mandis.columns.crop')}>
        <Select value={v.crop} onChange={set('crop')}>
          <option value="">{t('mandis.allCrops')}</option>
          {cropOptions.map((x) => <option key={x.id} value={x.id}>{pickName(x, i18n.language)}</option>)}
        </Select>
      </Field>
      <Field label={t('mandis.columns.basis')} required>
        <Select value={v.basis} onChange={set('basis')}>{BASES.map((b) => <option key={b} value={b}>{t(`mandis.basisName.${b}`)}</option>)}</Select>
      </Field>
      <Field label={t('mandis.columns.rate')} required error={(tried ? errors.rate : undefined) ?? server.rate}>
        <Input inputMode="decimal" unit={v.basis === 'percent' ? '%' : '₹'} value={v.rate} onChange={set('rate')} autoFocus={Boolean(c)} />
      </Field>
      <Field label={t('mandis.columns.treatment')} required>
        <Select value={v.treatment} onChange={set('treatment')}>
          {TREATMENTS[appliesTo].map((x) => <option key={x} value={x}>{t(`reports.treatments.${x}`)}</option>)}
        </Select>
      </Field>
      {v.treatment === 'firm_pays' && (
        <Field label={t('expenses.category')} required helper={t('mandis.fields.categoryHelper')} error={server.category}>
          <Select value={v.category} onChange={set('category')}>
            {EXPENSE_CATEGORY_KEYS.map((k) => <option key={k} value={k}>{t(`expenseCategory.${k}`)}</option>)}
          </Select>
        </Field>
      )}
      <Field label={t('mandis.columns.auto')}>
        <Select value={v.auto ? 'yes' : 'no'} onChange={set('auto')}>
          <option value="yes">{t('mandis.autoYesLong')}</option><option value="no">{t('mandis.autoNoLong')}</option>
        </Select>
      </Field>
      {server.form && <p className="text-sm text-danger sm:col-span-2" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2 sm:col-span-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button loading={saving} onClick={() => void save()}>{t('admin.charge.save')}</Button>
      </div>
    </div>
  )
}
