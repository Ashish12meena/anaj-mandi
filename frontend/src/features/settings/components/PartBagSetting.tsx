import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { errorText } from '@/services/api/errorText'
import { cn } from '@/utils/cn'
import type { PartBagRule } from '@/features/purchases/calculation/purchaseCalculation'

const MODES = ['never', 'any_weight', 'from_kg'] as const

/**
 * Mandi setting: when the loose weight of a part-filled bag counts as one more bag for per-bag charges
 * (owner review, 1 Dec 2026). Mandis differ: never / at any weight / only from a set weight such as 10 kg.
 * Render with key={mandiId} so switching mandi starts from that mandi's value.
 *
 * With `onSave` the rule is saved through it; `readOnly` shows it without the save button (staff).
 * Without either (the admin design screen) saving only says it is not saved yet.
 */
export function PartBagSetting({ initial, onSave, readOnly = false }: {
  initial: PartBagRule
  onSave?: (rule: PartBagRule) => Promise<unknown>
  readOnly?: boolean
}) {
  const { t } = useTranslation()
  const [mode, setMode] = useState<PartBagRule['mode']>(initial.mode)
  const [minKg, setMinKg] = useState(initial.minKg ?? '10')
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const minError = mode === 'from_kg' && !(/^\d+(\.\d{1,3})?$/.test(minKg.trim()) && Number(minKg) > 0 && Number(minKg) <= 1000)
    ? t('mandis.partBag.minError') : undefined

  const save = async () => {
    setTried(true)
    if (minError || saving) return
    if (!onSave) {
      toast(t('common.notSaved'))
      return
    }
    setSaving(true)
    try {
      await onSave(mode === 'from_kg' ? { mode, minKg: minKg.trim() } : { mode })
      toast.success(t('mandis.partBag.saved'))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Panel>
      <PanelHeader title={t('mandis.partBag.title')} description={t('mandis.partBag.note')} />
      <PanelBody className="space-y-4">
        <fieldset disabled={readOnly}>
          <legend className="sr-only">{t('mandis.partBag.title')}</legend>
          <div className="grid gap-3 md:grid-cols-3">
            {MODES.map((m) => (
              <div key={m} className={cn('rounded-lg border p-4', mode === m ? 'border-primary bg-primary-subtle' : 'border-line')}>
                <label className={cn('flex gap-3', !readOnly && 'cursor-pointer')}>
                  <input type="radio" name="partBag" value={m} checked={mode === m} onChange={() => setMode(m)} className="mt-1 accent-[var(--color-primary)]" />
                  <span className="min-w-0">
                    <span className="block font-medium text-ink">{t(`mandis.partBag.modes.${m}`)}</span>
                    <span className="text-sm text-ink-secondary">{t(`mandis.partBag.modes.${m}Note`)}</span>
                  </span>
                </label>
                {/* The weight box sits outside the radio's label: one label per control. */}
                {m === 'from_kg' && mode === 'from_kg' && (
                  <div className="mt-3 max-w-48 pl-7">
                    <Field label={t('mandis.partBag.minKg')} error={tried ? minError : undefined} required>
                      <Input value={minKg} onChange={(e) => setMinKg(e.target.value)} inputMode="decimal" unit={t('common.kg')} />
                    </Field>
                  </div>
                )}
              </div>
            ))}
          </div>
        </fieldset>

        <p className="rounded-md bg-surface-muted px-3 py-2 text-sm text-ink-secondary">
          {t(`mandis.partBag.example.${mode}`, { kg: minKg || '0' })}
        </p>

        {!readOnly && (
          <div className="flex justify-end">
            <Button loading={saving} onClick={() => void save()}>{t('mandis.partBag.save')}</Button>
          </div>
        )}
      </PanelBody>
    </Panel>
  )
}
