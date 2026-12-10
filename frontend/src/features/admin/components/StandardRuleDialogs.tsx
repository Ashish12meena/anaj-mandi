import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { ApiError, newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import type { RoundingMethod, RoundingTarget } from '@/features/purchases/calculation/purchaseCalculation'
import type { WeightBasis } from '@/features/settings/mandis'
import { adminMandisApi, type AdminBagWeight, type AdminMandiDetail, type AdminRoundingRule, type AdminWeightRule } from '../adminMandis'
import { useSystemCrops } from '../systemCrops'

/*
 * Weight deduction, rounding and bag weight rules of a supported mandi's standard settings. Unlike a
 * firm's own rules they have no dates: a change is made in place and reaches firms only when the
 * admin publishes and each firm's owner applies it from a date of their choosing.
 */

const WEIGHT_BASES: WeightBasis[] = ['per_bag_kg', 'per_quintal_kg', 'percent_of_gross']
const ROUNDING_TARGETS: RoundingTarget[] = ['bag_weight', 'gross_weight', 'weight_deduction', 'net_weight', 'charge_amount', 'gross_amount', 'net_payable']
const ROUNDING_MODES: RoundingMethod[] = ['half_up', 'half_down', 'up', 'down']

/** Field errors from the server on these fields, else one message for the form. */
function serverErrors(t: TFunction, error: unknown, fields: Record<string, string>): Record<string, string> {
  const hit = error instanceof ApiError ? error.errors.find((f) => f.field in fields) : undefined
  return hit ? { [hit.field]: fields[hit.field] } : { form: errorText(t, error) }
}

/** Saves through `run` with one idempotency key per opening; field errors come back mapped. */
function useSave(fields: Record<string, string>, onClose: () => void) {
  const { t } = useTranslation()
  const [key] = useState(newActionKey)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const save = async (run: (key: string) => Promise<unknown>) => {
    if (saving) return
    setSaving(true)
    try {
      await run(key)
      toast.success(t('admin.standard.saved'))
      onClose()
    } catch (error) {
      setServer(serverErrors(t, error, fields))
      setSaving(false)
    }
  }
  return { saving, server, clear: () => setServer({}), save }
}

function Actions({ saving, onClose, onSave, error, label }: { saving: boolean; onClose: () => void; onSave: () => void; error?: string; label?: ReactNode }) {
  const { t } = useTranslation()
  return (
    <>
      {error && <p className="text-sm text-danger sm:col-span-2" role="alert">{error}</p>}
      <div className="flex justify-end gap-2 sm:col-span-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button loading={saving} onClick={onSave}>{label ?? t('mandis.saveRule')}</Button>
      </div>
    </>
  )
}

// ------------------------------------------------------------------ weight deduction

export function StandardWeightRuleDialog({ mandi, editing, onClose }: {
  mandi: AdminMandiDetail; editing: { rule: AdminWeightRule | null } | null; onClose: () => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={editing?.rule ? t('mandis.weightChangeTitle') : t('mandis.weightAddTitle')} description={t('admin.standard.ruleBody')}>
      {editing && <WeightForm mandiId={mandi.id} rule={editing.rule} onClose={onClose} />}
    </Dialog>
  )
}

function WeightForm({ mandiId, rule, onClose }: { mandiId: string; rule: AdminWeightRule | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const crops = useSystemCrops()
  const [v, setV] = useState({ crop: rule?.crop?.id ?? '', basis: rule?.basis ?? ('per_bag_kg' as WeightBasis), value: rule?.value ?? '' })
  const [tried, setTried] = useState(false)
  const { saving, server, clear, save } = useSave({ value: t('mandis.valueInvalid') }, onClose)
  const valueOk = /^\d+(\.\d{1,4})?$/.test(v.value.trim()) && (v.basis !== 'percent_of_gross' || Number(v.value) <= 100)
  const error = valueOk ? undefined : t('mandis.valueInvalid')

  const submit = () => {
    setTried(true)
    if (error) return
    void save((key) => adminMandisApi.saveWeightRule(mandiId, rule?.id ?? null, { cropId: v.crop || null, basis: v.basis, value: v.value }, key))
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Field label={t('mandis.columns.crop')}>
        <Select value={v.crop} onChange={(e) => setV({ ...v, crop: e.target.value })}>
          <option value="">{t('mandis.allCrops')}</option>
          {(crops.data ?? []).filter((c) => c.active || c.id === rule?.crop?.id)
            .map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
        </Select>
      </Field>
      <Field label={t('mandis.columns.basis')} required>
        <Select value={v.basis} onChange={(e) => setV({ ...v, basis: e.target.value as WeightBasis })}>
          {WEIGHT_BASES.map((b) => <option key={b} value={b}>{t(`mandis.weightBasis.${b}`)}</option>)}
        </Select>
      </Field>
      <Field label={t('mandis.columns.value')} required error={(tried ? error : undefined) ?? server.value}>
        <Input inputMode="decimal" unit={v.basis === 'percent_of_gross' ? '%' : t('common.kg')} value={v.value} autoFocus
          onChange={(e) => { setV({ ...v, value: e.target.value }); clear() }} />
      </Field>
      <Actions saving={saving} onClose={onClose} onSave={submit} error={server.form} />
    </div>
  )
}

// ------------------------------------------------------------------ rounding

export function StandardRoundingRuleDialog({ mandi, editing, onClose }: {
  mandi: AdminMandiDetail; editing: { rule: AdminRoundingRule | null } | null; onClose: () => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={editing?.rule ? t('mandis.roundingChangeTitle', { target: t(`mandis.targets.${editing.rule.target}`) }) : t('mandis.roundingAddTitle')}
      description={t('admin.standard.ruleBody')}>
      {editing && <RoundingForm mandi={mandi} rule={editing.rule} onClose={onClose} />}
    </Dialog>
  )
}

function RoundingForm({ mandi, rule, onClose }: { mandi: AdminMandiDetail; rule: AdminRoundingRule | null; onClose: () => void }) {
  const { t } = useTranslation()
  const taken = new Set(mandi.roundingRules.map((r) => r.target))
  const free = ROUNDING_TARGETS.filter((x) => !taken.has(x))
  const [v, setV] = useState({ target: rule?.target ?? free[0] ?? 'net_weight', precision: rule?.precision ?? '1', mode: rule?.mode ?? ('half_up' as RoundingMethod) })
  const [tried, setTried] = useState(false)
  const { saving, server, clear, save } = useSave({ precision: t('mandis.precisionInvalid') }, onClose)
  const error = /^\d+(\.\d{1,4})?$/.test(v.precision.trim()) && Number(v.precision) > 0 ? undefined : t('mandis.precisionInvalid')

  const submit = () => {
    setTried(true)
    if (error) return
    void save((key) => adminMandisApi.saveRoundingRule(mandi.id, rule?.id ?? null, { target: v.target, precision: v.precision, mode: v.mode }, key))
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Field label={t('mandis.columns.target')} required helper={rule ? undefined : t('mandis.targetHelper')}>
        <Select value={v.target} disabled={Boolean(rule)} onChange={(e) => setV({ ...v, target: e.target.value as RoundingTarget })}>
          {(rule ? [rule.target] : ROUNDING_TARGETS).map((x) => (
            <option key={x} value={x} disabled={!rule && taken.has(x)}>{t(`mandis.targets.${x}`)}</option>
          ))}
        </Select>
      </Field>
      <Field label={t('mandis.columns.precision')} required helper={t('mandis.precisionHelper')} error={(tried ? error : undefined) ?? server.precision}>
        <Input inputMode="decimal" value={v.precision} onChange={(e) => { setV({ ...v, precision: e.target.value }); clear() }} autoFocus />
      </Field>
      <Field label={t('mandis.columns.mode')} required>
        <Select value={v.mode} onChange={(e) => setV({ ...v, mode: e.target.value as RoundingMethod })}>
          {ROUNDING_MODES.map((m) => <option key={m} value={m}>{t(`mandis.modes.${m}`)}</option>)}
        </Select>
      </Field>
      <Actions saving={saving} onClose={onClose} onSave={submit} error={server.form} />
    </div>
  )
}

// ------------------------------------------------------------------ bag weight

export function StandardBagWeightDialog({ mandi, editing, onClose }: {
  mandi: AdminMandiDetail; editing: { rule: AdminBagWeight | null } | null; onClose: () => void
}) {
  const { t, i18n } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={editing?.rule ? t('mandis.bagChangeTitle', { crop: pickName(editing.rule.crop, i18n.language) }) : t('mandis.bagAddTitle')}
      description={t('admin.detail.bagsNote')}>
      {editing && <BagForm mandi={mandi} rule={editing.rule} onClose={onClose} />}
    </Dialog>
  )
}

function BagForm({ mandi, rule, onClose }: { mandi: AdminMandiDetail; rule: AdminBagWeight | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const crops = useSystemCrops()
  const used = new Set(mandi.bagWeights.map((b) => b.crop.id))
  const choices = (crops.data ?? []).filter((c) => c.active && !used.has(c.id))
  const [v, setV] = useState({ crop: rule?.crop.id ?? '', kg: rule?.kg ?? '' })
  const [tried, setTried] = useState(false)
  const { saving, server, clear, save } = useSave({ bagWeightKg: t('crops.bagInvalid'), cropId: t('mandis.cropRequired') }, onClose)
  const crop = rule?.crop.id ?? v.crop
  const errors = {
    crop: crop ? undefined : t('mandis.cropRequired'),
    kg: /^\d+(\.\d{1,3})?$/.test(v.kg.trim()) && Number(v.kg) > 0 && Number(v.kg) <= 1000 ? undefined : t('crops.bagInvalid'),
  }

  const submit = () => {
    setTried(true)
    if (errors.crop || errors.kg) return
    void save((key) => adminMandisApi.saveBagWeight(mandi.id, rule?.id ?? null, { cropId: crop, kg: v.kg }, key))
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      {!rule && (
        <Field label={t('mandis.columns.crop')} required error={(tried ? errors.crop : undefined) ?? server.cropId}>
          <Select value={v.crop} onChange={(e) => { setV({ ...v, crop: e.target.value }); clear() }}>
            <option value="">{t('mandis.chooseCrop')}</option>
            {choices.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
          </Select>
        </Field>
      )}
      <Field label={t('mandis.columns.bagWeight')} required error={(tried ? errors.kg : undefined) ?? server.bagWeightKg}>
        <Input inputMode="decimal" unit={t('common.kg')} value={v.kg} autoFocus
          onChange={(e) => { setV({ ...v, kg: e.target.value }); clear() }} />
      </Field>
      <Actions saving={saving} onClose={onClose} onSave={submit} error={server.form} />
    </div>
  )
}
