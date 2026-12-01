import { useMemo, useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useForm, useWatch } from 'react-hook-form'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Building2, ChevronDown } from 'lucide-react'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, defaultGodownId, defaultMandiId, godowns, mandis, moneyAccounts, purchaseSamples, purchaseSettings, TODAY } from '@/mocks/data'
import { FarmerPicker } from '@/features/farmers/components/FarmerPicker'
import { previewPurchase, type ChargeLineResult } from './calculation/purchaseCalculation'
import { useChargeLines } from './calculation/useChargeLines'
import { CalculationPanel } from './components/CalculationPanel'
import { partBagHelperText } from './components/chargeText'
import { StickySummaryBar } from '@/components/data-display/StickySummaryBar'
import { OverrideDialog } from './components/OverrideDialog'
import { OneOffChargeDialog } from './components/OneOffChargeDialog'

type FormValues = {
  date: string
  mandiId: string
  farmerId: string
  cropId: string
  godownId: string
  weightMode: 'bags' | 'actual'
  bagCount: string
  bagWeightKg: string
  extraWeightKg: string
  actualWeightKg: string
  rate: string
  rateUnit: 'per_quintal' | 'per_kg'
  vehicleCount: string
  variety: string
  moisture: string
  quality: string
  lotRef: string
  vehicleNo: string
  weighmentRef: string
  notes: string
}

const DECIMAL = /^\d+(\.\d+)?$/

/**
 * Guideline 8.3 + 7: details -> weight and rate -> live calculation -> additional details.
 * Save Draft / Confirm Purchase are clearly different; leaving with unsaved input asks first.
 * Design phase: settings and farmers come from src/mocks; nothing is stored.
 */
export function NewPurchasePage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [params] = useSearchParams()
  const sample = purchaseSamples[params.get('sample') ?? '']   // design preview only (src/mocks)

  const { register, control, setValue, formState: { isDirty, touchedFields } } = useForm<FormValues>({
    defaultValues: {
      date: TODAY, mandiId: defaultMandiId, farmerId: sample?.farmerId ?? '', cropId: 'c1', godownId: defaultGodownId,
      weightMode: 'bags', bagCount: sample?.bagCount ?? '', bagWeightKg: '', extraWeightKg: '', actualWeightKg: '', rate: sample?.rate ?? '', rateUnit: 'per_quintal', vehicleCount: '1',
      variety: '', moisture: '', quality: '', lotRef: '', vehicleNo: '', weighmentRef: '', notes: '',
    },
    mode: 'onBlur',
  })
  const v = useWatch({ control }) as FormValues

  const charges = useChargeLines(purchaseSettings)
  const [addingOneOff, setAddingOneOff] = useState(false)
  const [overriding, setOverriding] = useState<ChargeLineResult | null>(null)
  const [tried, setTried] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [expensePaidFrom, setExpensePaidFrom] = useState<string>('unpaid')

  const preview = useMemo(() => previewPurchase({
    weightMode: v.weightMode, bagCount: v.bagCount, bagWeightKg: v.bagWeightKg, extraWeightKg: v.extraWeightKg, actualWeightKg: v.actualWeightKg,
    rate: v.rate, rateUnit: v.rateUnit, vehicleCount: v.vehicleCount, addedRuleIds: charges.addedRuleIds, lines: charges.lines,
  }, charges.settings), [v.weightMode, v.bagCount, v.bagWeightKg, v.extraWeightKg, v.actualWeightKg, v.rate, v.rateUnit, v.vehicleCount, charges.addedRuleIds, charges.lines, charges.settings])

  const dirty = isDirty || charges.changed

  const { leave, dialog: unsavedDialog } = useUnsavedGuard(dirty)

  // ---- validation (shown after a field is left, or after Confirm is pressed)
  const locked = Boolean(firm.lockDate && v.date && v.date <= firm.lockDate)
  const errors: Partial<Record<keyof FormValues, string>> = {}
  if (!v.date) errors.date = t('newPurchase.required')
  else if (locked) errors.date = t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate!) })
  if (!v.farmerId) errors.farmerId = t('newPurchase.required')
  if (!v.cropId) errors.cropId = t('newPurchase.required')
  if (firm.stockReceiptMode === 'on_confirm' && !v.godownId) errors.godownId = t('newPurchase.required')
  if (preview.missing.includes('bagCount') || preview.missing.includes('bagCountForRules'))
    errors.bagCount = t(preview.missing.includes('bagCount') ? 'newPurchase.missing.bagCount' : 'newPurchase.missing.bagCountForRules')
  if (preview.missing.includes('bagWeight')) errors.bagWeightKg = t('newPurchase.missing.bagWeight')
  if (preview.missing.includes('actualWeight')) errors.actualWeightKg = t('newPurchase.missing.actualWeight')
  if (preview.missing.includes('rate')) errors.rate = t('newPurchase.missing.rate')
  for (const k of ['bagCount', 'bagWeightKg', 'extraWeightKg', 'actualWeightKg', 'rate', 'vehicleCount', 'moisture'] as const) {
    if (v[k] && !DECIMAL.test(v[k].trim())) errors[k] = t('common.invalidNumber')
  }
  const show = (k: keyof FormValues) => (tried || touchedFields[k] ? errors[k] : undefined)
  const canConfirm = Object.keys(errors).length === 0 && preview.netPayable !== null

  const crop = crops.find((c) => c.id === v.cropId)
  const godown = godowns.find((g) => g.id === v.godownId)

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('newPurchase.title')}
        context={
          <span className="inline-flex items-center gap-1.5 rounded-md border border-line bg-surface px-2.5 py-1 text-sm text-ink">
            <Building2 className="size-4 text-primary" aria-hidden="true" />{t('newPurchase.firmContext', { firm: firm.name })}
          </span>
        }
        actions={<Link to="/purchases" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('common.back')}</Link>}
      />

      <form className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_420px]" onSubmit={(e) => e.preventDefault()} noValidate>
        <div className="space-y-6">
          <Panel>
            <PanelHeader title={t('newPurchase.sections.details')} />
            <PanelBody className="grid gap-4 md:grid-cols-2">
              <Field label={t('newPurchase.fields.date')} required error={show('date')}>
                <Input type="date" {...register('date')} />
              </Field>
              <Field label={t('newPurchase.fields.mandi')} required>
                <Select {...register('mandiId')}>
                  {mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
                </Select>
              </Field>
              <Field label={t('newPurchase.fields.farmer')} required error={show('farmerId')} className="md:col-span-2">
                <FarmerPicker value={v.farmerId} onChange={(id) => setValue('farmerId', id, { shouldDirty: true, shouldTouch: true })} />
              </Field>
              <Field label={t('newPurchase.fields.crop')} required error={show('cropId')}>
                <Select {...register('cropId')}>
                  {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
                </Select>
              </Field>
              {firm.stockReceiptMode === 'on_confirm' && (
                <Field label={t('newPurchase.fields.godown')} required helper={t('newPurchase.fields.godownHelper')} error={show('godownId')}>
                  <Select {...register('godownId')}>
                    {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
                  </Select>
                </Field>
              )}
            </PanelBody>
          </Panel>

          <Panel>
            <PanelHeader title={t('newPurchase.sections.weight')} />
            <PanelBody className="space-y-4">
              <fieldset>
                <legend className="mb-1.5 text-label font-medium text-ink">{t('newPurchase.fields.weightMode')}</legend>
                <div className="inline-flex rounded-md border border-line p-0.5" role="radiogroup">
                  {(['bags', 'actual'] as const).map((mode) => (
                    <label key={mode} className={cn('cursor-pointer rounded px-3 py-1.5 text-sm has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-focus',
                      v.weightMode === mode ? 'bg-primary-subtle font-medium text-primary' : 'text-ink-secondary hover:text-ink')}>
                      <input type="radio" value={mode} {...register('weightMode')} className="sr-only" />
                      {t(mode === 'bags' ? 'newPurchase.fields.modeBags' : 'newPurchase.fields.modeActual')}
                    </label>
                  ))}
                </div>
              </fieldset>

              <div className={cn('grid gap-4', v.weightMode === 'bags' ? 'sm:grid-cols-2 lg:grid-cols-4' : 'md:grid-cols-3')}>
                <Field label={t('newPurchase.fields.bagCount')} required={v.weightMode === 'bags'} error={show('bagCount')}>
                  <Input inputMode="numeric" unit={t('common.bags')} {...register('bagCount')} />
                </Field>
                {v.weightMode === 'bags' ? (
                  <Field label={t('newPurchase.fields.bagWeight')} required error={show('bagWeightKg')}
                    helper={preview.bagWeight ? t(`newPurchase.fields.bagWeightSource.${preview.bagWeight.source}`) : undefined}>
                    <Input inputMode="decimal" unit={t('common.kg')} placeholder={purchaseSettings.bagWeightDefault?.value} {...register('bagWeightKg')} />
                  </Field>
                ) : (
                  <Field label={t('newPurchase.fields.actualWeight')} required error={show('actualWeightKg')}>
                    <Input inputMode="decimal" unit={t('common.kg')} {...register('actualWeightKg')} />
                  </Field>
                )}
                {v.weightMode === 'bags' && (
                  <Field label={t('newPurchase.fields.extraWeight')} helper={partBagHelperText(charges.settings.partBag, t)} error={show('extraWeightKg')}>
                    <Input inputMode="decimal" unit={t('common.kg')} placeholder="0" {...register('extraWeightKg')} />
                  </Field>
                )}
                <Field label={t('newPurchase.fields.vehicles')} error={show('vehicleCount')}>
                  <Input inputMode="numeric" {...register('vehicleCount')} />
                </Field>
              </div>

              <div className="grid gap-4 md:grid-cols-3">
                <Field label={t('newPurchase.fields.rate')} required error={show('rate')} className="md:col-span-2">
                  <Input inputMode="decimal" unit={`₹ ${v.rateUnit === 'per_quintal' ? t('common.perQtl') : t('common.perKg')}`} {...register('rate')} />
                </Field>
                <Field label={t('newPurchase.fields.rateUnit')} required>
                  <Select {...register('rateUnit')}>
                    <option value="per_quintal">₹ {t('common.perQtl')}</option>
                    <option value="per_kg">₹ {t('common.perKg')}</option>
                  </Select>
                </Field>
              </div>
            </PanelBody>
          </Panel>

          <Panel>
            <details className="group">
              <summary className="flex cursor-pointer list-none items-center justify-between px-5 py-4 [&::-webkit-details-marker]:hidden">
                <span>
                  <span className="block text-base font-semibold text-ink">{t('newPurchase.sections.additional')}</span>
                  <span className="block text-xs text-ink-secondary">{t('newPurchase.fields.recordOnly')}</span>
                </span>
                <ChevronDown className="size-4 text-ink-secondary transition-transform group-open:rotate-180" aria-hidden="true" />
              </summary>
              <div className="grid gap-4 border-t border-line p-5 md:grid-cols-2">
                <Field label={t('newPurchase.fields.variety')}><Input {...register('variety')} /></Field>
                <Field label={t('newPurchase.fields.moisture')} error={show('moisture')}><Input inputMode="decimal" unit="%" {...register('moisture')} /></Field>
                <Field label={t('newPurchase.fields.quality')}><Input {...register('quality')} /></Field>
                <Field label={t('newPurchase.fields.lotRef')}><Input {...register('lotRef')} /></Field>
                <Field label={t('newPurchase.fields.vehicleNo')}><Input {...register('vehicleNo')} /></Field>
                <Field label={t('newPurchase.fields.weighmentRef')}><Input {...register('weighmentRef')} /></Field>
                <Field label={t('newPurchase.fields.notes')} className="md:col-span-2">
                  <textarea rows={3} className="w-full rounded-md border border-line bg-surface px-3 py-2 text-sm" {...register('notes')} />
                </Field>
              </div>
            </details>
          </Panel>
        </div>

        <CalculationPanel
          id="purchase-calculation"
          preview={preview}
          settings={charges.settings}
          rate={v.rate && DECIMAL.test(v.rate) ? v.rate : undefined}
          rateUnit={v.rateUnit}
          bagCount={v.bagCount && DECIMAL.test(v.bagCount) ? v.bagCount : undefined}
          optionalRules={charges.optionalRules}
          onOverride={setOverriding}
          onToggleRemove={charges.toggleRemove}
          onAdd={charges.addOptional}
          onAddOneOff={() => setAddingOneOff(true)}
          actions={
            <>
              {tried && !canConfirm && <p role="alert" className="mr-auto self-center text-xs font-medium text-danger">{t('newPurchase.fixErrors')}</p>}
              <Button variant="secondary" onClick={() => leave('/purchases', t('newPurchase.draftSaved'))}>{t('newPurchase.saveDraft')}</Button>
              <Button onClick={() => { setTried(true); if (canConfirm) setReviewing(true) }}>{t('newPurchase.confirm')}</Button>
            </>
          }
        />
      </form>

      <StickySummaryBar
        targetId="purchase-calculation"
        label={t('newPurchase.calc.netPayable')}
        value={preview.netPayable ? formatRupees(preview.netPayable.value) : '–'}
      />

      <OverrideDialog
        line={overriding}
        name={overriding ? pickName({ name_en: overriding.rule.nameEn, name_hi: overriding.rule.nameHi }, i18n.language) : ''}
        onClose={() => setOverriding(null)}
        onApply={(amount, reason) => overriding && charges.override(overriding.rule.id, amount, reason)}
      />
      <OneOffChargeDialog open={addingOneOff} onOpenChange={setAddingOneOff} onAdd={charges.addOneOff} />

      {/* Guideline 8.3 / 9.3: say exactly what confirming will change. */}
      <Dialog
        open={reviewing}
        onOpenChange={setReviewing}
        title={t('newPurchase.confirmTitle')}
        description={t('newPurchase.confirmBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setReviewing(false)}>{t('common.back')}</Button>
            <Button onClick={() => { setReviewing(false); leave('/purchases', t('newPurchase.confirmed')) }}>{t('newPurchase.confirm')}</Button>
          </>
        }
      >
        {preview.netPayable && (
          <div className="space-y-4">
            <p className="text-sm font-semibold text-ink">{t('newPurchase.effects.title')}</p>
            <ul className="space-y-2 text-sm text-ink">
              <Effect>{t('newPurchase.effects.billNo')}</Effect>
              <Effect>{t('newPurchase.effects.payable', { amount: formatRupees(preview.netPayable.value) })}</Effect>
              <Effect>{firm.stockReceiptMode === 'on_confirm' && crop && godown
                ? t('newPurchase.effects.stock', { weight: formatKg(preview.netWeight!.value, t('common.kg')), crop: pickName(crop, i18n.language), godown: godown.name_en })
                : t('newPurchase.effects.stockLater')}</Effect>
              {preview.firmChargesTotal.gt(0) && <Effect>{t('newPurchase.effects.expenses', { amount: formatRupees(preview.firmChargesTotal) })}</Effect>}
              <Effect muted>{t('newPurchase.effects.noCash')}</Effect>
            </ul>
            {preview.firmChargesTotal.gt(0) && (
              <Field label={t('newPurchase.expensePaid')}>
                <Select value={expensePaidFrom} onChange={(e) => setExpensePaidFrom(e.target.value)}>
                  <option value="unpaid">{t('newPurchase.expenseUnpaid')}</option>
                  {moneyAccounts.map((a) => <option key={a.id} value={a.id}>{t('newPurchase.expensePaidFrom', { account: a.name })}</option>)}
                </Select>
              </Field>
            )}
          </div>
        )}
      </Dialog>

      {unsavedDialog}
    </div>
  )
}

function Effect({ children, muted }: { children: ReactNode; muted?: boolean }) {
  return (
    <li className={cn('flex gap-2', muted && 'text-ink-secondary')}>
      <span className="mt-2 size-1.5 shrink-0 rounded-full bg-primary" aria-hidden="true" />
      <span>{children}</span>
    </li>
  )
}
