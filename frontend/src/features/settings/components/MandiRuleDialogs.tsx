import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'
import { Loader2 } from 'lucide-react'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { ApiError } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import type { RoundingMethod, RoundingTarget } from '@/features/purchases/calculation/purchaseCalculation'
import { useCrops } from '../crops'
import {
  dayBefore, firstOpenDate, mandisApi, useStandardUpdate,
  type BagWeightRule, type MandiRules, type RoundingRule, type RuleKind, type SupportedMandi,
  type WeightBasis, type WeightRule,
} from '../mandis'
import { rateText, weightText } from '../rateText'

const WEIGHT_BASES: WeightBasis[] = ['per_bag_kg', 'per_quintal_kg', 'percent_of_gross']
const ROUNDING_TARGETS: RoundingTarget[] = ['bag_weight', 'gross_weight', 'weight_deduction', 'net_weight', 'charge_amount', 'gross_amount', 'net_payable']
const ROUNDING_MODES: RoundingMethod[] = ['half_up', 'half_down', 'up', 'down']

/** The earliest date a rule (or its successor) may start: after the lock date, and not before the rule. */
function earliest(rules: MandiRules, ruleFrom?: string): string {
  return [firstOpenDate(rules.today, rules.lockDate), ruleFrom ?? ''].sort().at(-1)!
}

/** Field errors from the server on these fields, else one message for the form. */
function serverErrors(t: TFunction, error: unknown, fields: Record<string, string>): Record<string, string> {
  const hit = error instanceof ApiError ? error.errors.find((f) => f.field in fields) : undefined
  return hit ? { [hit.field]: fields[hit.field] } : { form: errorText(t, error) }
}

function DateField({ rules, rule, value, onChange, error }: {
  rules: MandiRules; rule: { from: string } | null; value: string; onChange: (v: string) => void; error?: string
}) {
  const { t } = useTranslation()
  const min = earliest(rules, rule?.from)
  const helper = rule && value ? (value === rule.from ? t('mandis.replaceNote') : t('mandis.closeNote', { date: formatDate(dayBefore(value)) })) : t('mandis.fields.fromHelper')
  return (
    <Field label={t('mandis.fields.from')} required error={error} helper={helper}>
      <Input type="date" value={value} min={min} onChange={(e) => onChange(e.target.value)} />
    </Field>
  )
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

export function WeightRuleDialog({ firmId, rules, editing, onClose }: {
  firmId: string; rules: MandiRules; editing: { rule: WeightRule | null } | null; onClose: () => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={editing?.rule ? t('mandis.weightChangeTitle') : t('mandis.weightAddTitle')}
      description={editing?.rule ? t('mandis.changeNote') : t('mandis.weightNote')}>
      {editing && <WeightForm key={editing.rule?.id ?? 'new'} firmId={firmId} rules={rules} rule={editing.rule} onClose={onClose} />}
    </Dialog>
  )
}

function WeightForm({ firmId, rules, rule, onClose }: { firmId: string; rules: MandiRules; rule: WeightRule | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const crops = useCrops(firmId)
  const [v, setV] = useState({ crop: rule?.crop?.id ?? '', basis: rule?.basis ?? ('per_bag_kg' as WeightBasis), value: rule?.value ?? '', from: earliest(rules, rule?.from) })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const valueOk = /^\d+(\.\d{1,4})?$/.test(v.value.trim()) && (v.basis !== 'percent_of_gross' || Number(v.value) <= 100)
  const errors = {
    value: valueOk ? undefined : t('mandis.valueInvalid'),
    from: v.from && v.from >= earliest(rules, rule?.from) ? undefined : t('mandis.fromTooEarly', { date: formatDate(earliest(rules, rule?.from)) }),
  }

  const save = async () => {
    setTried(true)
    if (saving || errors.value || errors.from) return
    setSaving(true)
    try {
      await mandisApi.saveWeightRule(firmId, rules.mandiId, rule?.id ?? null, { cropId: v.crop || null, basis: v.basis, value: v.value, from: v.from })
      toast.success(t('mandis.saved'))
      onClose()
    } catch (error) {
      setServer(serverErrors(t, error, { value: t('mandis.valueInvalid') }))
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Field label={t('mandis.columns.crop')}>
        <Select value={v.crop} onChange={(e) => setV({ ...v, crop: e.target.value })}>
          <option value="">{t('mandis.allCrops')}</option>
          {(crops.data?.crops ?? []).filter((c) => c.isActive || c.id === rule?.crop?.id)
            .map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
        </Select>
      </Field>
      <Field label={t('mandis.columns.basis')} required>
        <Select value={v.basis} onChange={(e) => setV({ ...v, basis: e.target.value as WeightBasis })}>
          {WEIGHT_BASES.map((b) => <option key={b} value={b}>{t(`mandis.weightBasis.${b}`)}</option>)}
        </Select>
      </Field>
      <Field label={t('mandis.columns.value')} required error={(tried ? errors.value : undefined) ?? server.value}>
        <Input inputMode="decimal" unit={v.basis === 'percent_of_gross' ? '%' : t('common.kg')} value={v.value} autoFocus
          onChange={(e) => { setV({ ...v, value: e.target.value }); setServer({}) }} />
      </Field>
      <DateField rules={rules} rule={rule} value={v.from} onChange={(from) => setV({ ...v, from })} error={tried ? errors.from : undefined} />
      <Actions saving={saving} onClose={onClose} onSave={() => void save()} error={server.form} />
    </div>
  )
}

// ------------------------------------------------------------------ rounding

export function RoundingRuleDialog({ firmId, rules, editing, onClose }: {
  firmId: string; rules: MandiRules; editing: { rule: RoundingRule | null } | null; onClose: () => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={editing?.rule ? t('mandis.roundingChangeTitle', { target: t(`mandis.targets.${editing.rule.target}`) }) : t('mandis.roundingAddTitle')}
      description={editing?.rule ? t('mandis.changeNote') : t('mandis.roundingAddBody')}>
      {editing && <RoundingForm key={editing.rule?.id ?? 'new'} firmId={firmId} rules={rules} rule={editing.rule} onClose={onClose} />}
    </Dialog>
  )
}

function RoundingForm({ firmId, rules, rule, onClose }: { firmId: string; rules: MandiRules; rule: RoundingRule | null; onClose: () => void }) {
  const { t } = useTranslation()
  const taken = new Set(rules.roundingRules.filter((r) => r.isActive && r.to === null).map((r) => r.target))
  const free = ROUNDING_TARGETS.filter((x) => !taken.has(x))
  const [v, setV] = useState({
    target: rule?.target ?? free[0] ?? 'net_weight', precision: rule?.precision ?? '1', mode: rule?.mode ?? ('half_up' as RoundingMethod),
    from: earliest(rules, rule?.from),
  })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const errors = {
    precision: /^\d+(\.\d{1,4})?$/.test(v.precision.trim()) && Number(v.precision) > 0 ? undefined : t('mandis.precisionInvalid'),
    from: v.from && v.from >= earliest(rules, rule?.from) ? undefined : t('mandis.fromTooEarly', { date: formatDate(earliest(rules, rule?.from)) }),
  }

  const save = async () => {
    setTried(true)
    if (saving || errors.precision || errors.from) return
    setSaving(true)
    try {
      await mandisApi.saveRoundingRule(firmId, rules.mandiId, rule?.id ?? null, { target: v.target, precision: v.precision, mode: v.mode, from: v.from })
      toast.success(t('mandis.saved'))
      onClose()
    } catch (error) {
      setServer(serverErrors(t, error, { precision: t('mandis.precisionInvalid') }))
      setSaving(false)
    }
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
      <Field label={t('mandis.columns.precision')} required helper={t('mandis.precisionHelper')} error={(tried ? errors.precision : undefined) ?? server.precision}>
        <Input inputMode="decimal" value={v.precision} onChange={(e) => { setV({ ...v, precision: e.target.value }); setServer({}) }} autoFocus />
      </Field>
      <Field label={t('mandis.columns.mode')} required>
        <Select value={v.mode} onChange={(e) => setV({ ...v, mode: e.target.value as RoundingMethod })}>
          {ROUNDING_MODES.map((m) => <option key={m} value={m}>{t(`mandis.modes.${m}`)}</option>)}
        </Select>
      </Field>
      <DateField rules={rules} rule={rule} value={v.from} onChange={(from) => setV({ ...v, from })} error={tried ? errors.from : undefined} />
      <Actions saving={saving} onClose={onClose} onSave={() => void save()} error={server.form} />
    </div>
  )
}

// ------------------------------------------------------------------ bag weight

export function BagWeightDialog({ firmId, rules, editing, onClose }: {
  firmId: string; rules: MandiRules; editing: { rule: BagWeightRule | null } | null; onClose: () => void
}) {
  const { t, i18n } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={editing?.rule ? t('mandis.bagChangeTitle', { crop: pickName(editing.rule.crop, i18n.language) }) : t('mandis.bagAddTitle')}
      description={t('mandis.bagBody')}>
      {editing && <BagForm key={editing.rule?.id ?? 'new'} firmId={firmId} rules={rules} rule={editing.rule} onClose={onClose} />}
    </Dialog>
  )
}

function BagForm({ firmId, rules, rule, onClose }: { firmId: string; rules: MandiRules; rule: BagWeightRule | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const crops = useCrops(firmId)
  const set = new Set(rules.bagWeights.filter((b) => b.isActive && b.to === null).map((b) => b.crop.id))
  const choices = (crops.data?.crops ?? []).filter((c) => c.isActive && !set.has(c.id))
  const [v, setV] = useState({ crop: rule?.crop.id ?? '', kg: rule?.kg ?? '', from: earliest(rules, rule?.from) })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const crop = rule?.crop.id ?? v.crop
  const errors = {
    crop: crop ? undefined : t('mandis.cropRequired'),
    kg: (v.kg.trim() === '' && rule) || (/^\d+(\.\d{1,3})?$/.test(v.kg.trim()) && Number(v.kg) > 0 && Number(v.kg) <= 1000)
      ? undefined : t('crops.bagInvalid'),
    from: v.from && v.from >= earliest(rules, rule?.from) ? undefined : t('mandis.fromTooEarly', { date: formatDate(earliest(rules, rule?.from)) }),
  }

  const save = async () => {
    setTried(true)
    if (saving || errors.crop || errors.kg || errors.from) return
    setSaving(true)
    try {
      await mandisApi.setBagWeight(firmId, rules.mandiId, crop, v.kg, v.from)
      toast.success(t('mandis.saved'))
      onClose()
    } catch (error) {
      setServer(serverErrors(t, error, { bagWeightKg: t('crops.bagInvalid') }))
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2">
      {!rule && (
        <Field label={t('mandis.columns.crop')} required error={tried ? errors.crop : undefined}>
          <Select value={v.crop} onChange={(e) => setV({ ...v, crop: e.target.value })}>
            <option value="">{t('mandis.chooseCrop')}</option>
            {choices.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
          </Select>
        </Field>
      )}
      <Field label={t('mandis.columns.bagWeight')} required={!rule} helper={rule ? t('mandis.bagClearHelper') : undefined}
        error={(tried ? errors.kg : undefined) ?? server.bagWeightKg}>
        <Input inputMode="decimal" unit={t('common.kg')} value={v.kg} autoFocus
          onChange={(e) => { setV({ ...v, kg: e.target.value }); setServer({}) }} />
      </Field>
      <DateField rules={rules} rule={rule} value={v.from} onChange={(from) => setV({ ...v, from })} error={tried ? errors.from : undefined} />
      <Actions saving={saving} onClose={onClose} onSave={() => void save()} error={server.form} />
    </div>
  )
}

// ------------------------------------------------------------------ stop a rule

/** `to`: the last day of a rule a later change has already closed; stopping can only bring it forward. */
export type Stopping = { kind: RuleKind; id: string; name: string; from: string; to: string | null }

export function EndRuleDialog({ firmId, rules, stopping, onClose }: {
  firmId: string; rules: MandiRules; stopping: Stopping | null; onClose: () => void
}) {
  const { t } = useTranslation()
  return (
    <Dialog open={stopping !== null} onOpenChange={(o) => !o && onClose()}
      title={t('mandis.stopTitle', { name: stopping?.name ?? '' })} description={t('mandis.stopBody')}>
      {stopping && <EndForm key={stopping.id} firmId={firmId} rules={rules} stopping={stopping} onClose={onClose} />}
    </Dialog>
  )
}

function EndForm({ firmId, rules, stopping, onClose }: { firmId: string; rules: MandiRules; stopping: Stopping; onClose: () => void }) {
  const { t } = useTranslation()
  const min = earliest(rules, stopping.from)
  const [from, setFrom] = useState(min)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const tooEarly = !from || from < min
  const tooLate = !tooEarly && stopping.to !== null && from > stopping.to

  const save = async () => {
    if (saving || tooEarly || tooLate) return
    setSaving(true)
    try {
      await mandisApi.endRule(firmId, rules.mandiId, stopping.kind, stopping.id, from)
      toast.success(t('mandis.stopped'))
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-4">
      <Field label={t('mandis.stopFrom')} required
        error={tooEarly ? t('mandis.fromTooEarly', { date: formatDate(min) }) : tooLate ? t('mandis.stopTooLate', { date: formatDate(stopping.to!) }) : undefined}
        helper={from && !tooEarly && !tooLate ? (from === stopping.from ? t('mandis.stopSameDay') : t('mandis.stopLastDay', { date: formatDate(dayBefore(from)) })) : undefined}>
        <Input type="date" value={from} min={min} max={stopping.to ?? undefined} onChange={(e) => setFrom(e.target.value)} />
      </Field>
      {error && <p className="text-sm text-danger" role="alert">{error}</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button variant="destructive" loading={saving} onClick={() => void save()}>{t('mandis.stopConfirm')}</Button>
      </div>
    </div>
  )
}

// ------------------------------------------------------------------ add a mandi

export function AddMandiDialog({ firmId, available, open, onClose }: {
  firmId: string; available: SupportedMandi[]; open: boolean; onClose: () => void
}) {
  const { t, i18n } = useTranslation()
  const [mandiId, setMandiId] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const chosen = available.find((m) => m.id === mandiId)

  const close = () => {
    setMandiId('')
    setError(undefined)
    onClose()
  }
  const save = async () => {
    if (saving || !chosen) return
    setSaving(true)
    try {
      await mandisApi.add(firmId, chosen.id)
      toast.success(t('mandis.mandiAdded', { name: pickName(chosen, i18n.language) }))
      setSaving(false)
      close()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('mandis.addMandiTitle')} description={t('mandis.addMandiBody')}>
      <div className="grid gap-4">
        <Field label={t('mandis.mandi')} required>
          <Select value={mandiId} onChange={(e) => { setMandiId(e.target.value); setError(undefined) }} autoFocus>
            <option value="">{t('mandis.chooseMandi')}</option>
            {available.map((m) => (
              <option key={m.id} value={m.id}>{pickName(m, i18n.language)}{m.district ? ` — ${m.district}, ${m.state}` : ''}</option>
            ))}
          </Select>
        </Field>
        {error && <p className="text-sm text-danger" role="alert">{error}</p>}
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button disabled={!chosen} loading={saving} onClick={() => void save()}>{t('mandis.addMandi')}</Button>
        </div>
      </div>
    </Dialog>
  )
}

// ------------------------------------------------------------------ standard update

/** "Updated standard charges": the owner reviews each change and applies them all from a date. */
export function StandardUpdateDialog({ firmId, rules, open, onClose }: {
  firmId: string; rules: MandiRules; open: boolean; onClose: () => void
}) {
  const { t, i18n } = useTranslation()
  const update = useStandardUpdate(firmId, rules.mandiId, open)
  const min = firstOpenDate(rules.today, rules.lockDate)
  const [from, setFrom] = useState(min)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const tooEarly = !from || from < min
  const crop = (c: { name_en: string; name_hi: string | null } | null) => (c ? pickName(c, i18n.language) : t('mandis.allCrops'))

  type Row = { key: string; what: string; current: string | null; standard: string | null }
  const rows: Row[] = !update.data ? [] : [
    ...update.data.charges.map((c, i) => {
      const r = (c.current ?? c.standard)!
      return {
        key: `c${i}`, what: `${r.nameEn} · ${crop(r.crop)}`,
        current: c.current && rateText(c.current, t), standard: c.standard && rateText(c.standard, t),
      }
    }),
    ...update.data.weightRules.map((c, i) => ({
      key: `w${i}`, what: `${t('mandis.tabs.weight')} · ${crop((c.current ?? c.standard)!.crop)}`,
      current: c.current && `${t(`mandis.weightBasis.${c.current.basis}`)}: ${weightText(c.current, t)}`,
      standard: c.standard && `${t(`mandis.weightBasis.${c.standard.basis}`)}: ${weightText(c.standard, t)}`,
    })),
    ...update.data.roundingRules.map((c, i) => ({
      key: `r${i}`, what: t(`mandis.targets.${(c.current ?? c.standard)!.target}`),
      current: c.current && `${c.current.precision} · ${t(`mandis.modes.${c.current.mode}`)}`,
      standard: c.standard && `${c.standard.precision} · ${t(`mandis.modes.${c.standard.mode}`)}`,
    })),
    ...update.data.bagWeights.map((c, i) => ({
      key: `b${i}`, what: `${t('mandis.columns.bagWeight')} · ${crop((c.current ?? c.standard)!.crop)}`,
      current: c.current && `${c.current.kg} ${t('common.kg')}`, standard: c.standard && `${c.standard.kg} ${t('common.kg')}`,
    })),
  ]

  const apply = async () => {
    if (saving || tooEarly) return
    setSaving(true)
    try {
      await mandisApi.applyStandardUpdate(firmId, rules.mandiId, from)
      toast.success(t('mandis.applied', { date: formatDate(from) }))
      setSaving(false)
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && onClose()}
      className="sm:max-w-2xl"
      title={t('mandis.reviewTitle')}
      description={t('mandis.reviewBody')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>{t('mandis.notNow')}</Button>
          <Button loading={saving} disabled={!update.data || tooEarly} onClick={() => void apply()}>
            {t('mandis.applyFrom', { date: from ? formatDate(from) : '' })}
          </Button>
        </>
      }
    >
      {update.isPending && (
        <div className="flex justify-center py-8" role="status">
          <Loader2 className="size-5 animate-spin text-primary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
        </div>
      )}
      {update.isError && <p className="text-sm text-danger" role="alert">{errorText(t, update.error)}</p>}
      {update.data && (
        <div className="space-y-4">
          {rows.length === 0 ? <p className="text-sm text-ink-secondary">{t('mandis.reviewNoChanges')}</p> : (
            <table className="w-full text-sm">
              <thead><tr className="text-left text-xs text-ink-secondary">
                <th className="py-1 pr-3 font-medium">{t('mandis.reviewWhat')}</th><th className="pr-3 font-medium">{t('mandis.yours')}</th><th className="font-medium">{t('mandis.standard')}</th>
              </tr></thead>
              <tbody className="divide-y divide-line">
                {rows.map((r) => (
                  <tr key={r.key}>
                    <td className="py-2 pr-3 font-medium">{r.what}</td>
                    <td className="pr-3 tabular">{r.current ?? <span className="text-ink-secondary">{t('mandis.reviewNew')}</span>}</td>
                    <td className="tabular font-medium text-primary">{r.standard ?? <span className="font-normal text-ink-secondary">{t('mandis.reviewRemoved')}</span>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <Field label={t('mandis.applyDate')} helper={from && !tooEarly ? t('mandis.applyDateHelper', { date: formatDate(dayBefore(from)) }) : undefined}
            error={tooEarly ? t('mandis.fromTooEarly', { date: formatDate(min) }) : undefined}>
            <Input type="date" value={from} min={min} onChange={(e) => { setFrom(e.target.value); setError(undefined) }} />
          </Field>
          {error && <p className="text-sm text-danger" role="alert">{error}</p>}
        </div>
      )}
    </Dialog>
  )
}
