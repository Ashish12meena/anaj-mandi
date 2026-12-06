import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { ApiError } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import type { ChargeBasis, ChargeTreatment } from '@/features/purchases/calculation/purchaseCalculation'
import { useCrops } from '../crops'
import { dayBefore, firstOpenDate, mandisApi, type AppliesTo, type ChargeRule, type MandiRules } from '../mandis'
import { categoryName } from '../rateText'

const BASES: ChargeBasis[] = ['per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed']
/** Worked examples for the preview: PRD 9.6 (purchase) and 17.5 (sale). */
const EXAMPLE = {
  purchase: { qtl: new Decimal('49.5'), kg: new Decimal('4950'), bags: new Decimal(100), gross: new Decimal('123750') },
  sale: { qtl: new Decimal(40), kg: new Decimal(4000), bags: new Decimal(80), gross: new Decimal(108000) },
}
const TREATMENTS: Record<AppliesTo, ChargeTreatment[]> = {
  purchase: ['deduct_from_farmer', 'firm_pays'],
  sale: ['deduct_from_invoice', 'firm_pays', 'other_party'],
}

export type ChargeEditing = { rule: ChargeRule | null; appliesTo: AppliesTo }

/**
 * Add a charge, or change one - PRD 5.4. Changing closes the current rule the day before the new
 * date and starts a new one; on the rule's own start date the new terms replace it. Past bills
 * keep their snapshot. The preview works the charge out on the PRD example.
 */
export function ChargeRuleDialog({ firmId, rules, editing, onClose }: {
  firmId: string; rules: MandiRules; editing: ChargeEditing | null; onClose: () => void
}) {
  const { t } = useTranslation()
  const r = editing?.rule ?? null
  const appliesTo = editing?.appliesTo ?? 'purchase'
  return (
    <Dialog
      open={editing !== null}
      onOpenChange={(o) => !o && onClose()}
      className="sm:max-w-2xl"
      title={r ? t('mandis.changeTitle', { name: r.nameEn }) : t(`mandis.addTitle.${appliesTo}`)}
      description={r ? t('mandis.changeNote') : t('mandis.addBody')}
    >
      {editing && <ChargeForm key={r?.id ?? appliesTo} firmId={firmId} rules={rules} rule={r} appliesTo={appliesTo} onClose={onClose} />}
    </Dialog>
  )
}

function ChargeForm({ firmId, rules, rule: r, appliesTo, onClose }: {
  firmId: string; rules: MandiRules; rule: ChargeRule | null; appliesTo: AppliesTo; onClose: () => void
}) {
  const { t, i18n } = useTranslation()
  const crops = useCrops(firmId)
  const minDate = [firstOpenDate(rules.today, rules.lockDate), r?.from ?? ''].sort().at(-1)!
  const categories = rules.expenseCategories.filter((c) => c.isActive || c.id === r?.expenseCategoryId)
  const misc = categories.find((c) => c.systemKey === 'misc')?.id ?? categories[0]?.id ?? ''
  const [v, setV] = useState(() => ({
    nameEn: r?.nameEn ?? '', nameHi: r?.nameHi ?? '', crop: r?.crop?.id ?? '', basis: r?.basis ?? ('per_quintal' as ChargeBasis),
    rate: r?.rate ?? '', treatment: r?.treatment ?? TREATMENTS[appliesTo][0], category: r?.expenseCategoryId ?? misc,
    auto: r ? r.autoApply : true, from: minDate,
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
    from: !v.from || v.from < minDate ? t('mandis.fromTooEarly', { date: formatDate(minDate) }) : undefined,
  }
  const ex = EXAMPLE[appliesTo]
  const rate = rateOk ? new Decimal(v.rate) : null
  const example = !rate ? null : ({
    per_quintal: rate.times(ex.qtl), per_kg: rate.times(ex.kg), per_bag: rate.times(ex.bags), per_vehicle: rate,
    percent: ex.gross.times(rate).div(100), fixed: rate,
  } satisfies Record<ChargeBasis, Decimal>)[v.basis].toDecimalPlaces(2, Decimal.ROUND_HALF_UP)

  const cropOptions = (crops.data?.crops ?? []).filter((c) => c.isActive || c.id === r?.crop?.id)

  const save = async () => {
    setTried(true)
    if (saving || Object.values(errors).some(Boolean)) return
    setSaving(true)
    try {
      await mandisApi.saveCharge(firmId, rules.mandiId, r?.id ?? null, {
        appliesTo, cropId: v.crop || null, nameEn: v.nameEn, nameHi: v.nameHi, basis: v.basis, rate: v.rate,
        treatment: v.treatment, expenseCategoryId: v.treatment === 'firm_pays' ? v.category || null : null, autoApply: v.auto, from: v.from,
      })
      toast.success(t('mandis.saved'))
      onClose()
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (fields.includes('rate')) setServer({ rate: t('mandis.rateInvalid') })
      else if (fields.includes('nameEn')) setServer({ nameEn: t('mandis.nameRequired') })
      else if (fields.includes('expenseCategoryId')) setServer({ category: t('mandis.categoryRequired') })
      else if (fields.includes('treatment')) setServer({ form: t('mandis.treatmentInvalid') })
      else setServer({ form: errorText(t, error) })
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Field label={t('mandis.fields.nameEn')} required error={(tried ? errors.nameEn : undefined) ?? server.nameEn}>
        <Input value={v.nameEn} onChange={set('nameEn')} maxLength={100} autoFocus={!r} />
      </Field>
      <Field label={t('mandis.fields.nameHi')} helper={t('mandis.fields.nameHiHelper')}>
        <Input value={v.nameHi} onChange={set('nameHi')} maxLength={100} lang="hi" />
      </Field>
      <Field label={t('mandis.columns.crop')}>
        <Select value={v.crop} onChange={set('crop')}>
          <option value="">{t('mandis.allCrops')}</option>
          {cropOptions.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
        </Select>
      </Field>
      <Field label={t('mandis.columns.basis')} required>
        <Select value={v.basis} onChange={set('basis')}>{BASES.map((b) => <option key={b} value={b}>{t(`mandis.basisName.${b}`)}</option>)}</Select>
      </Field>
      <Field label={t('mandis.columns.rate')} required error={(tried ? errors.rate : undefined) ?? server.rate}>
        <Input inputMode="decimal" unit={v.basis === 'percent' ? '%' : '₹'} value={v.rate} onChange={set('rate')} autoFocus={Boolean(r)} />
      </Field>
      <Field label={t('mandis.columns.treatment')} required>
        <Select value={v.treatment} onChange={set('treatment')}>
          {TREATMENTS[appliesTo].map((x) => <option key={x} value={x}>{t(`reports.treatments.${x}`)}</option>)}
        </Select>
      </Field>
      {v.treatment === 'firm_pays' && (
        <Field label={t('mandis.columns.category')} required helper={t('mandis.fields.categoryHelper')} error={server.category}>
          <Select value={v.category} onChange={set('category')}>
            {categories.map((c) => <option key={c.id} value={c.id}>{categoryName(c, t, i18n.language)}</option>)}
          </Select>
        </Field>
      )}
      <Field label={t('mandis.columns.auto')}>
        <Select value={v.auto ? 'yes' : 'no'} onChange={set('auto')}>
          <option value="yes">{t('mandis.autoYesLong')}</option><option value="no">{t('mandis.autoNoLong')}</option>
        </Select>
      </Field>
      <Field label={t('mandis.fields.from')} required error={(tried ? errors.from : undefined) ?? server.from}
        helper={r && v.from ? (v.from === r.from ? t('mandis.replaceNote') : t('mandis.closeNote', { date: formatDate(dayBefore(v.from)) })) : t('mandis.fields.fromHelper')}>
        <Input type="date" value={v.from} min={minDate} onChange={set('from')} />
      </Field>

      <div className="rounded-lg bg-primary-subtle px-4 py-3 text-sm sm:col-span-2">
        <p className="font-medium text-primary">{t('mandis.preview')}</p>
        <p className="mt-1 text-ink">
          {t(`mandis.example.${appliesTo}`)}{' '}
          {example ? <strong className="tabular">{t('mandis.exampleResult', { amount: formatRupees(example) })}</strong> : t('mandis.exampleWaiting')}
        </p>
        {example && <p className="mt-1 text-xs text-ink-secondary">{t(`mandis.effect.${v.treatment}`)}</p>}
      </div>

      {server.form && <p className="text-sm text-danger sm:col-span-2" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2 sm:col-span-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button loading={saving} onClick={() => void save()}>{t('mandis.saveRule')}</Button>
      </div>
    </div>
  )
}
