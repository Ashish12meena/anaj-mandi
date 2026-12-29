import { useEffect, useMemo, useState, type ReactNode } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { useForm, useWatch } from 'react-hook-form'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Building2, ChevronDown, FileText } from 'lucide-react'
import { toast } from 'sonner'
import { RecordSkeleton } from '@/components/feedback/Skeleton'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { USE_BACKEND } from '@/app/config'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { errorText } from '@/services/api/errorText'
import { newActionKey } from '@/services/api/client'
import { purchaseSamples } from '@/mocks/data'
import { FarmerPicker } from '@/features/farmers/components/FarmerPicker'
import { useFirmMandis, useMandiRules } from '@/features/settings/mandis'
import { useCrops } from '@/features/settings/crops'
import { useGodowns } from '@/features/stock/godowns'
import { useMoneyAccounts } from '@/features/cash-bank/moneyAccounts'
import { previewPurchase, type ChargeLineResult, type PurchaseSettings } from './calculation/purchaseCalculation'
import { actualWeightInKg, type WeightUnit } from './calculation/actualWeight'
import { useChargeLines } from './calculation/useChargeLines'
import { CalculationPanel } from './components/CalculationPanel'
import { partBagHelperText } from './components/chargeText'
import { StickySummaryBar } from '@/components/data-display/StickySummaryBar'
import { OverrideDialog } from './components/OverrideDialog'
import { SameParchiWarning } from './components/SameParchiWarning'
import { OneOffChargeDialog } from './components/OneOffChargeDialog'
import { businessToday, purchasesApi, usePurchase, usePurchaseSettings, type PurchaseForm, type PurchaseRecord } from './purchases'

const DECIMAL = /^\d+(\.\d+)?$/
const NO_RULES: PurchaseSettings = { bagWeightDefault: null, weightDeductions: [], amountWeightBasis: 'net_weight', charges: [], rounding: {} }

/** The crop of the last purchase saved in this browser, per firm. */
const lastCropKey = (firmId: string) => `mandi.lastPurchaseCrop.${firmId}`
function readLastCrop(firmId: string): string | null {
  try { return localStorage.getItem(lastCropKey(firmId)) } catch { return null }
}
function rememberCrop(firmId: string, cropId: string) {
  if (!cropId) return
  try { localStorage.setItem(lastCropKey(firmId), cropId) } catch { /* private mode */ }
}

/**
 * New purchase, or a saved draft opened again (/purchases/:id/edit). Guideline 8.3 + 7: details ->
 * weight and rate -> live calculation -> additional details. Save Draft / Confirm Purchase are
 * clearly different; leaving with unsaved input asks first.
 */
export function NewPurchasePage() {
  const { id } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const draft = usePurchase(firm.id, id)

  if (!id) return <PurchaseEditor />
  if (draft.isPending) return <div className="space-y-6"><PageHeader title={t('newPurchase.editTitle')} /><RecordSkeleton /></div>
  if (draft.isError || !draft.data.editable) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('newPurchase.editTitle')} />
        <Panel><EmptyState icon={FileText} message={draft.isError ? errorText(t, draft.error) : t('newPurchase.notEditable')}
          action={<ActionLink to={`/purchases/${id}`} className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</ActionLink>} /></Panel>
      </div>
    )
  }
  return <PurchaseEditor key={draft.data.id} draft={draft.data} />
}

function PurchaseEditor({ draft }: { draft?: PurchaseRecord }) {
  const { t, i18n } = useTranslation()
  const { firm, can } = useFirm()
  const [params] = useSearchParams()
  const sample = draft || USE_BACKEND ? undefined : purchaseSamples[params.get('sample') ?? '']   // design preview only (src/mocks)

  const mandiList = useFirmMandis(firm.id).data?.mandis ?? []
  const cropList = (useCrops(firm.id).data?.crops ?? []).filter((c) => c.isActive || c.id === draft?.crop?.id)
  const godownList = (useGodowns(firm.id).data?.godowns ?? []).filter((g) => g.isActive || g.id === draft?.godown?.id)
  const accounts = (useMoneyAccounts(firm.id).data ?? []).filter((a) => a.isActive)

  const { register, control, setValue, getValues, formState: { isDirty, touchedFields } } = useForm<PurchaseForm>({
    defaultValues: draft ? {
      date: draft.date, mandiId: draft.mandi?.id ?? '', farmerId: draft.farmer?.id ?? '', cropId: draft.crop?.id ?? '',
      godownId: draft.godown?.id ?? '', weightMode: draft.weightMode, bagCount: draft.bagCount, bagWeightKg: draft.bagWeightKg,
      extraWeightKg: draft.extraWeightKg, actualWeightKg: draft.actualWeightKg, rate: draft.rate, rateUnit: draft.rateUnit,
      vehicleCount: draft.vehicleCount, variety: draft.details.variety, moisture: draft.details.moisture, quality: draft.details.quality,
      lotRef: draft.details.lotRef, vehicleNo: draft.details.vehicleNo, weighmentRef: draft.details.weighmentRef, notes: draft.details.notes,
    } : {
      date: businessToday(), mandiId: '', farmerId: sample?.farmerId ?? '', cropId: USE_BACKEND ? '' : 'c1', godownId: '',
      weightMode: 'bags', bagCount: sample?.bagCount ?? '', bagWeightKg: '', extraWeightKg: '', actualWeightKg: '', rate: sample?.rate ?? '', rateUnit: 'per_quintal', vehicleCount: '1',
      variety: '', moisture: '', quality: '', lotRef: '', vehicleNo: '', weighmentRef: '', notes: '',
    },
    mode: 'onBlur',
  })
  const v = useWatch({ control }) as PurchaseForm

  // The firm's default mandi and godown, once they are known (not a change by the user).
  const defaultMandi = mandiList.find((m) => m.isDefault)?.id ?? mandiList[0]?.id
  const defaultGodown = godownList.find((g) => g.isDefault && g.isActive)?.id
  useEffect(() => { if (!getValues('mandiId') && defaultMandi) setValue('mandiId', defaultMandi) }, [defaultMandi, getValues, setValue])
  useEffect(() => { if (!getValues('godownId') && defaultGodown) setValue('godownId', defaultGodown) }, [defaultGodown, getValues, setValue])

  // A new purchase starts with the crop of the last one saved here, or the firm's only crop.
  const lastCrop = readLastCrop(firm.id)
  const defaultCrop = draft ? undefined : cropList.find((c) => c.id === lastCrop)?.id ?? (cropList.length === 1 ? cropList[0].id : undefined)
  useEffect(() => { if (!getValues('cropId') && defaultCrop) setValue('cropId', defaultCrop) }, [defaultCrop, getValues, setValue])

  const rules = usePurchaseSettings(firm.id, v.mandiId, v.cropId, v.date)
  const categories = (useMandiRules(firm.id, v.mandiId || undefined).data?.expenseCategories ?? [])
    .filter((c) => c.isActive).map((c) => ({ id: c.id, systemKey: c.systemKey, name: c.name_en }))
  const charges = useChargeLines(rules.data ?? NO_RULES, draft?.choices && {
    lines: draft.choices.lines, addedRuleIds: draft.choices.addedRuleIds, oneOffs: draft.choices.oneOffs,
  })
  const [addingOneOff, setAddingOneOff] = useState(false)
  const [overriding, setOverriding] = useState<ChargeLineResult | null>(null)
  const [tried, setTried] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [expensePaidFrom, setExpensePaidFrom] = useState<string>('unpaid')
  const [draftId, setDraftId] = useState<string | null>(draft?.id ?? null)
  // One key each for creating this draft and confirming it: a double tap or retry saves once.
  const [createKey] = useState(newActionKey)
  const [confirmKey] = useState(newActionKey)
  const [busy, setBusy] = useState(false)

  // The actual weight may be typed in quintals. A bag weight typed in bags mode does not apply to it.
  const [weightUnit, setWeightUnit] = useState<WeightUnit>('kg')
  const defaultBagKg = charges.settings.bagWeightDefault?.value
  const actualWeightKg = actualWeightInKg(v.actualWeightKg, weightUnit)
  const bagWeightKg = v.weightMode === 'bags' ? v.bagWeightKg : ''

  const preview = useMemo(() => previewPurchase({
    weightMode: v.weightMode, bagCount: v.bagCount, bagWeightKg, extraWeightKg: v.extraWeightKg, actualWeightKg,
    rate: v.rate, rateUnit: v.rateUnit, vehicleCount: v.vehicleCount, addedRuleIds: charges.addedRuleIds, lines: charges.lines,
  }, charges.settings), [v.weightMode, v.bagCount, bagWeightKg, v.extraWeightKg, actualWeightKg, v.rate, v.rateUnit, v.vehicleCount, charges.addedRuleIds, charges.lines, charges.settings])

  /** Actual weight with no bags typed: the full bags the calculation uses. */
  const workedOutBags = v.weightMode === 'actual' && !v.bagCount.trim() ? preview.bagCount?.toFixed() : undefined

  const dirty = isDirty || charges.changed
  const { leave, dialog: unsavedDialog } = useUnsavedGuard(dirty)

  // ---- validation (shown after a field is left, or after Confirm is pressed)
  const locked = Boolean(firm.lockDate && v.date && v.date <= firm.lockDate)
  const errors: Partial<Record<keyof PurchaseForm, string>> = {}
  if (!v.date) errors.date = t('newPurchase.required')
  else if (locked) errors.date = t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate!) })
  if (!v.mandiId) errors.mandiId = t('newPurchase.required')
  if (!v.farmerId) errors.farmerId = t('newPurchase.required')
  if (!v.cropId) errors.cropId = t('newPurchase.required')
  if (firm.stockReceiptMode === 'on_confirm' && !v.godownId) errors.godownId = t('newPurchase.required')
  if (preview.missing.includes('bagCount') || preview.missing.includes('bagCountForRules'))
    errors.bagCount = t(preview.missing.includes('bagCount') ? 'newPurchase.missing.bagCount' : 'newPurchase.missing.bagCountForRules')
  if (preview.missing.includes('bagWeight')) errors.bagWeightKg = t('newPurchase.missing.bagWeight')
  if (preview.missing.includes('actualWeight')) errors.actualWeightKg = t('newPurchase.missing.actualWeight')
  if (preview.missing.includes('rate')) errors.rate = t('newPurchase.missing.rate')
  const formatErrors: (keyof PurchaseForm)[] = []
  for (const k of ['bagCount', 'bagWeightKg', 'extraWeightKg', 'actualWeightKg', 'rate', 'vehicleCount', 'moisture'] as const) {
    if (v[k] && !DECIMAL.test(v[k].trim())) { errors[k] = t('common.invalidNumber'); formatErrors.push(k) }
  }
  for (const k of ['bagCount', 'vehicleCount'] as const) {
    if (v[k] && DECIMAL.test(v[k].trim()) && !/^\d+$/.test(v[k].trim())) { errors[k] = t('common.invalidNumber'); formatErrors.push(k) }
  }
  const show = (k: keyof PurchaseForm) => (tried || touchedFields[k] ? errors[k] : undefined)
  const canConfirm = Object.keys(errors).length === 0 && preview.netPayable !== null && rules.data !== undefined
  // A draft may be incomplete, but what it has must be well formed.
  const canSaveDraft = !!v.date && !locked && !!v.mandiId && formatErrors.length === 0

  const crop = cropList.find((c) => c.id === v.cropId)
  const godown = godownList.find((g) => g.id === v.godownId)
  const choices = () => ({ addedRuleIds: charges.addedRuleIds, oneOffs: charges.oneOffs, lines: charges.lines })

  /** Save the draft (create or change); keeps its id so a retry changes the same draft. */
  const saveDraft = async () => {
    const saved = await purchasesApi.save(firm.id, draftId, { ...getValues(), bagWeightKg, actualWeightKg }, choices(), createKey)
    setDraftId(saved.id)
    rememberCrop(firm.id, getValues('cropId'))
    return saved
  }

  const onSaveDraft = async () => {
    setTried(true)
    if (!canSaveDraft || busy) return
    setBusy(true)
    try {
      await saveDraft()
      leave('/purchases', t(USE_BACKEND ? 'newPurchase.savedDraft' : 'newPurchase.draftSaved'))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setBusy(false)
    }
  }

  const onConfirm = async () => {
    if (!preview.netPayable || busy) return
    setBusy(true)
    try {
      const saved = await saveDraft()
      const confirmed = await purchasesApi.confirm(firm.id, saved.id, {
        expectedNetPayable: preview.netPayable.value.toFixed(2),
        expenseAccountId: expensePaidFrom === 'unpaid' ? null : expensePaidFrom,
      }, confirmKey)
      setReviewing(false)
      if (USE_BACKEND) leave(`/purchases/${confirmed.id}`, t('newPurchase.confirmedNo', { billNo: confirmed.billNo }))
      else leave('/purchases', t('newPurchase.confirmed'))
    } catch (error) {
      setReviewing(false)
      toast.error(errorText(t, error))
      void rules.refetch()
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={draft ? t('newPurchase.editTitle') : t('newPurchase.title')}
        context={
          <span className="inline-flex items-center gap-1.5 rounded-md border border-line bg-surface px-2.5 py-1 text-sm text-ink">
            <Building2 className="size-4 text-primary" aria-hidden="true" />{t('newPurchase.firmContext', { firm: firm.name })}
          </span>
        }
        actions={<ActionLink to="/purchases" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('common.back')}</ActionLink>}
      />

      <form className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_420px]" onSubmit={(e) => e.preventDefault()} noValidate>
        <div className="space-y-6">
          <Panel>
            <PanelHeader title={t('newPurchase.sections.details')} />
            <PanelBody className="grid gap-4 md:grid-cols-2">
              <Field label={t('newPurchase.fields.date')} required error={show('date')}>
                <Input type="date" {...register('date')} />
              </Field>
              <Field label={t('newPurchase.fields.mandi')} required error={show('mandiId')}>
                {/* key: a select shows its first option when the saved one loads after it; built again, it shows the saved one. */}
                <Select key={mandiList.length} {...register('mandiId')}>
                  {mandiList.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
                </Select>
              </Field>
              <Field label={t('newPurchase.fields.farmer')} required error={show('farmerId')} className="md:col-span-2">
                <FarmerPicker value={v.farmerId} onChange={(id) => setValue('farmerId', id, { shouldDirty: true, shouldTouch: true })} />
              </Field>
              <div className="md:col-span-2">
                <Field label={t('newPurchase.fields.lotRef')} helper={t('newPurchase.fields.lotRefHelper')}><Input maxLength={500} {...register('lotRef')} /></Field>
                <SameParchiWarning number={v.lotRef} mandiId={v.mandiId} date={v.date} exceptId={draftId} />
              </div>
              <Field label={t('newPurchase.fields.crop')} required error={show('cropId')}>
                <Select key={cropList.length} {...register('cropId')}>
                  <option value="" disabled>–</option>
                  {cropList.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
                </Select>
              </Field>
              {firm.stockReceiptMode === 'on_confirm' && (
                <Field label={t('newPurchase.fields.godown')} required helper={t('newPurchase.fields.godownHelper')} error={show('godownId')}>
                  <Select key={godownList.length} {...register('godownId')}>
                    <option value="" disabled>–</option>
                    {godownList.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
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

              <div className={cn('grid gap-4', v.weightMode === 'bags' ? 'sm:grid-cols-2 lg:grid-cols-4' : 'sm:grid-cols-2')}>
                {v.weightMode === 'actual' && (
                  <>
                    <Field label={t('newPurchase.fields.actualWeight')} required error={show('actualWeightKg')}
                      helper={weightUnit === 'quintal' && preview.grossWeight ? t('newPurchase.fields.actualWeightInKg', { weight: formatKg(actualWeightKg, t('common.kg')) }) : undefined}>
                      <Input inputMode="decimal" unit={t(weightUnit === 'kg' ? 'common.kg' : 'common.qtl')} {...register('actualWeightKg')} />
                    </Field>
                    <Field label={t('newPurchase.fields.actualWeightUnit')}>
                      <Select value={weightUnit} onChange={(e) => setWeightUnit(e.target.value as WeightUnit)}>
                        <option value="kg">{t('common.kg')}</option>
                        <option value="quintal">{t('common.qtl')}</option>
                      </Select>
                    </Field>
                  </>
                )}
                <Field label={t('newPurchase.fields.bagCount')} required={v.weightMode === 'bags'} error={show('bagCount')}
                  helper={workedOutBags ? t('newPurchase.fields.bagCountSuggested', { bagWeight: formatKg(preview.bagWeight!.value, t('common.kg')) }) : undefined}>
                  <Input inputMode="numeric" unit={t('common.bags')} placeholder={workedOutBags} {...register('bagCount')} />
                </Field>
                {v.weightMode === 'bags' && (
                  <Field label={t('newPurchase.fields.bagWeight')} required error={show('bagWeightKg')}
                    helper={preview.bagWeight ? t(`newPurchase.fields.bagWeightSource.${preview.bagWeight.source}`) : undefined}>
                    <Input inputMode="decimal" unit={t('common.kg')} placeholder={defaultBagKg} {...register('bagWeightKg')} />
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
            <details className="group" open={Boolean(draft && Object.entries(draft.details).some(([k, value]) => k !== 'lotRef' && value))}>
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
          bagCount={preview.bagCount?.toFixed()}
          optionalRules={charges.optionalRules}
          onOverride={setOverriding}
          onToggleRemove={charges.toggleRemove}
          canOverride={can('purchase.override_charge')}
          onAdd={charges.addOptional}
          onAddOneOff={() => setAddingOneOff(true)}
          actions={
            <>
              {rules.isPending && v.mandiId && <p role="status" className="mr-auto self-center text-xs text-ink-secondary">{t('newPurchase.loadingSettings')}</p>}
              {tried && !canConfirm && <p role="alert" className="mr-auto self-center text-xs font-medium text-danger">{t('newPurchase.fixErrors')}</p>}
              <Button variant="secondary" disabled={busy} onClick={() => void onSaveDraft()}>{t('newPurchase.saveDraft')}</Button>
              {can('purchase.confirm') && <Button disabled={busy} onClick={() => { setTried(true); if (canConfirm) setReviewing(true) }}>{t('newPurchase.confirm')}</Button>}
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
      <OneOffChargeDialog open={addingOneOff} onOpenChange={setAddingOneOff} onAdd={charges.addOneOff}
        categories={categories.length > 0 ? categories : undefined} />

      {/* Guideline 8.3 / 9.3: say exactly what confirming will change. */}
      <Dialog
        open={reviewing}
        onOpenChange={(o) => !busy && setReviewing(o)}
        title={t('newPurchase.confirmTitle')}
        description={t('newPurchase.confirmBody')}
        footer={
          <>
            <Button variant="secondary" disabled={busy} onClick={() => setReviewing(false)}>{t('common.back')}</Button>
            <Button disabled={busy} onClick={() => void onConfirm()}>{t('newPurchase.confirm')}</Button>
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
                ? t('newPurchase.effects.stock', { weight: formatKg(preview.netWeight!.value, t('common.kg')), crop: pickName(crop, i18n.language), godown: godown.name })
                : t('newPurchase.effects.stockLater')}</Effect>
              {preview.firmChargesTotal.gt(0) && <Effect>{t('newPurchase.effects.expenses', { amount: formatRupees(preview.firmChargesTotal) })}</Effect>}
              <Effect muted>{t('newPurchase.effects.noCash')}</Effect>
            </ul>
            {preview.firmChargesTotal.gt(0) && (
              <Field label={t('newPurchase.expensePaid')}>
                <Select value={expensePaidFrom} onChange={(e) => setExpensePaidFrom(e.target.value)}>
                  <option value="unpaid">{t('newPurchase.expenseUnpaid')}</option>
                  {accounts.map((a) => <option key={a.id} value={a.id}>{t('newPurchase.expensePaidFrom', { account: a.name })}</option>)}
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
