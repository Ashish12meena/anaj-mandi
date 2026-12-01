import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { formatDate, formatRupees } from '@/utils/format'
import { crops, TODAY } from '@/mocks/data'
import { EXPENSE_CATEGORIES } from '@/mocks/money'
import type { RuleVersion } from '@/mocks/settings'

const BASES = ['per_quintal', 'per_kg', 'per_bag', 'per_vehicle', 'percent', 'fixed'] as const
/** Worked examples for the preview: PRD 9.6 (purchase) and 17.5 (sale). */
const EXAMPLE = {
  purchase: { qtl: new Decimal('49.5'), kg: new Decimal('4950'), bags: new Decimal(100), gross: new Decimal('123750') },
  sale: { qtl: new Decimal(40), kg: new Decimal(4000), bags: new Decimal(80), gross: new Decimal(108000) },
}

/**
 * Add a charge, or change a rate - PRD 5.4. Changing a rate closes the old rule the day before
 * the new effective date and starts a new one; past transactions keep their snapshot. The preview
 * works the charge out on the PRD example so the owner sees what the rule means in rupees.
 */
export function ChargeRuleDialog({ editing, onClose }: { editing: { rule: RuleVersion | null; appliesTo: 'purchase' | 'sale' } | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const r = editing?.rule
  const appliesTo = editing?.appliesTo ?? 'purchase'
  // Opened fresh each time (the parent changes the key), so the form starts from the rule.
  const [v, setV] = useState(() => r
    ? { nameEn: r.nameEn, nameHi: r.nameHi ?? '', crop: r.crop ?? '', basis: r.basis as string, rate: r.rate, treatment: r.treatment as string, category: r.expenseCategory ?? 'misc', auto: r.autoApply ? 'yes' : 'no', from: TODAY }
    : { nameEn: '', nameHi: '', crop: '', basis: 'per_quintal', rate: '', treatment: appliesTo === 'purchase' ? 'deduct_from_farmer' : 'deduct_from_invoice', category: 'misc', auto: 'yes', from: TODAY })
  const [tried, setTried] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  const rateOk = /^\d+(\.\d{1,4})?$/.test(v.rate.trim()) && Number(v.rate) > 0
  const errors = { nameEn: !v.nameEn.trim() ? t('mandis.nameRequired') : undefined, rate: !rateOk ? t('mandis.rateInvalid') : undefined, from: v.from < TODAY ? t('mandis.fromPast') : undefined }
  const ex = EXAMPLE[appliesTo]
  const rate = rateOk ? new Decimal(v.rate) : null
  const example = !rate ? null : ({
    per_quintal: rate.times(ex.qtl), per_kg: rate.times(ex.kg), per_bag: rate.times(ex.bags), per_vehicle: rate,
    percent: ex.gross.times(rate).div(100), fixed: rate,
  } as Record<string, Decimal>)[v.basis].toDecimalPlaces(2, Decimal.ROUND_HALF_UP)
  const treatments = appliesTo === 'purchase' ? ['deduct_from_farmer', 'firm_pays'] : ['deduct_from_invoice', 'firm_pays', 'other_party']
  const dayBefore = (d: string) => { const x = new Date(`${d}T00:00:00Z`); x.setUTCDate(x.getUTCDate() - 1); return x.toISOString().slice(0, 10) }

  return (
    <Dialog
      open={editing !== null}
      onOpenChange={(o) => !o && onClose()}
      className="sm:max-w-2xl"
      title={r ? t('mandis.changeTitle', { name: r.nameEn }) : t(`mandis.addTitle.${appliesTo}`)}
      description={r ? t('mandis.changeBody', { closeDate: formatDate(dayBefore(v.from)), from: formatDate(v.from) }) : t('mandis.addBody')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (Object.values(errors).some(Boolean)) return; onClose(); toast(t('common.notSaved')) }}>{t('mandis.saveRule')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('mandis.fields.nameEn')} required error={tried ? errors.nameEn : undefined}><Input value={v.nameEn} onChange={set('nameEn')} disabled={Boolean(r)} /></Field>
        <Field label={t('mandis.fields.nameHi')} helper={t('mandis.fields.nameHiHelper')}><Input value={v.nameHi} onChange={set('nameHi')} lang="hi" /></Field>
        <Field label={t('mandis.columns.crop')}>
          <Select value={v.crop} onChange={set('crop')}>
            <option value="">{t('mandis.allCrops')}</option>
            {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
          </Select>
        </Field>
        <Field label={t('mandis.columns.basis')} required>
          <Select value={v.basis} onChange={set('basis')}>{BASES.map((b) => <option key={b} value={b}>{t(`mandis.basisName.${b}`)}</option>)}</Select>
        </Field>
        <Field label={t('mandis.columns.rate')} required error={tried ? errors.rate : undefined}>
          <Input inputMode="decimal" unit={v.basis === 'percent' ? '%' : '₹'} value={v.rate} onChange={set('rate')} />
        </Field>
        <Field label={t('mandis.columns.treatment')} required>
          <Select value={v.treatment} onChange={set('treatment')}>{treatments.map((x) => <option key={x} value={x}>{t(`reports.treatments.${x}`)}</option>)}</Select>
        </Field>
        {v.treatment === 'firm_pays' && (
          <Field label={t('mandis.columns.category')} required helper={t('mandis.fields.categoryHelper')}>
            <Select value={v.category} onChange={set('category')}>{EXPENSE_CATEGORIES.map((c) => <option key={c} value={c}>{t(`expenseCategory.${c}`)}</option>)}</Select>
          </Field>
        )}
        <Field label={t('mandis.columns.auto')}>
          <Select value={v.auto} onChange={set('auto')}><option value="yes">{t('mandis.autoYesLong')}</option><option value="no">{t('mandis.autoNoLong')}</option></Select>
        </Field>
        <Field label={t('mandis.fields.from')} required error={tried ? errors.from : undefined} helper={t('mandis.fields.fromHelper')}>
          <Input type="date" value={v.from} min={TODAY} onChange={set('from')} />
        </Field>

        <div className="rounded-lg bg-primary-subtle px-4 py-3 text-sm sm:col-span-2">
          <p className="font-medium text-primary">{t('mandis.preview')}</p>
          <p className="mt-1 text-ink">
            {t(`mandis.example.${appliesTo}`)}{' '}
            {example ? <strong className="tabular">{t('mandis.exampleResult', { amount: formatRupees(example) })}</strong> : t('mandis.exampleWaiting')}
          </p>
          {example && <p className="mt-1 text-xs text-ink-secondary">{t(`mandis.effect.${v.treatment}`)}</p>}
        </div>
      </div>
    </Dialog>
  )
}
