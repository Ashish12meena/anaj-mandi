import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Calculator, CloudOff, Info, Loader2, RotateCcw, Wifi } from 'lucide-react'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { errorText } from '@/services/api/errorText'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useOnlineStatus } from '@/hooks/useOnlineStatus'
import { pickName } from '@/i18n'
import { formatDateTime, formatKg } from '@/utils/format'
import { useFirm } from '@/app/providers/FirmProvider'
import { EmptyState } from '@/components/feedback/EmptyState'
import { partBagHelperText } from '@/features/purchases/components/chargeText'
import { cn } from '@/utils/cn'
import { previewPurchase, type ChargeLineResult, type PurchaseSettings } from '@/features/purchases/calculation/purchaseCalculation'
import { actualWeightInKg, type WeightUnit } from '@/features/purchases/calculation/actualWeight'
import { bundleKey, storedBundle, useSettingsBundle, type SettingsBundle } from './settingsBundle'
import { useChargeLines } from '@/features/purchases/calculation/useChargeLines'
import { CalculationPanel } from '@/features/purchases/components/CalculationPanel'
import { OverrideDialog } from '@/features/purchases/components/OverrideDialog'
import { OneOffChargeDialog } from '@/features/purchases/components/OneOffChargeDialog'

const EMPTY = { mandiId: '', cropId: '', weightMode: 'bags' as 'bags' | 'actual', bagCount: '', bagWeightKg: '', extraWeightKg: '', actualWeightKg: '', vehicleCount: '1', rate: '', rateUnit: 'per_quintal' as 'per_quintal' | 'per_kg' }
const DECIMAL = /^\d+(\.\d+)?$/
const NO_RULES: PurchaseSettings = { bagWeightDefault: null, weightDeductions: [], amountWeightBasis: 'net_weight', charges: [], rounding: {} }

/**
 * Offline purchase calculator - PRD 9.10, guideline 8.4. Same calculation code and the same
 * charge-line handling as New Purchase, so the same inputs give the same result. No farmer,
 * nothing saved, nothing sent later; works on the settings last downloaded to the device
 * (settingsBundle.ts), which are downloaded again whenever the app is online.
 */
export function PurchaseCalculatorPage() {
  const { firm } = useFirm()
  const { bundle, downloading, failed, error, retry } = useSettingsBundle(firm.id)
  return <CalculatorScreen bundle={bundle} download={{ downloading, failed, error, retry }} />
}

/**
 * The calculator when the server cannot be reached and nobody can be signed in: the settings this
 * device last downloaded (RequireAuth opens it at /purchase-calculator).
 */
export function OfflineCalculatorPage() {
  return <CalculatorScreen bundle={storedBundle()} />
}

type Download = { downloading: boolean; failed: boolean; error: unknown; retry: () => void }

function CalculatorScreen({ bundle, download }: { bundle: SettingsBundle | undefined; download?: Download }) {
  const { t } = useTranslation()
  if (bundle && bundle.mandis.length > 0 && bundle.crops.length > 0) {
    return <CalculatorForm key={bundle.firmId} bundle={bundle} />
  }
  return (
    <div className="space-y-6">
      <PageHeader title={t('calculator.title')} description={t('calculator.description')} />
      <Panel><NotReady bundle={bundle} download={download} /></Panel>
    </div>
  )
}

/**
 * Why the calculator cannot open yet, and what to do: settings still downloading, the download
 * failed, never downloaded to this device, or downloaded but the firm has no active mandi or crop.
 */
function NotReady({ bundle, download }: { bundle: SettingsBundle | undefined; download?: Download }) {
  const { t } = useTranslation()
  if (bundle) {
    const noMandis = bundle.mandis.length === 0
    const noCrops = bundle.crops.length === 0
    const message = t(noMandis && noCrops ? 'calculator.noMandisNoCrops' : noMandis ? 'calculator.noMandis' : 'calculator.noCrops')
    // Offline nobody is signed in, so there is no one to send to the settings.
    return <EmptyState icon={Calculator} message={message} action={download && <FixSettings missing={noMandis ? 'mandis' : 'crops'} />} />
  }
  if (download?.downloading) {
    return (
      <div className="flex flex-col items-center gap-3 px-6 py-12" role="status">
        <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
        <p className="text-sm text-ink-secondary">{t('calculator.downloading')}</p>
      </div>
    )
  }
  if (download?.failed) {
    return (
      <EmptyState icon={CloudOff}
        message={<span role="alert">{t('calculator.downloadFailed', { reason: errorText(t, download.error) })}</span>}
        action={<Button variant="secondary" onClick={download.retry}><RotateCcw aria-hidden="true" />{t('calculator.retry')}</Button>} />
    )
  }
  return <EmptyState icon={Calculator} message={t('calculator.noSettings')} />
}

/** A link to the settings that are missing, or who to ask when the person may not change them. */
function FixSettings({ missing }: { missing: 'mandis' | 'crops' }) {
  const { t } = useTranslation()
  const { canOpen } = useFirm()
  const to = `/settings/${missing}`
  if (!canOpen(to)) return <p className="text-sm text-ink-secondary">{t('calculator.askOwner')}</p>
  return (
    <ActionLink to={to} className={buttonVariants({ variant: 'secondary' })}>
      {t(missing === 'mandis' ? 'calculator.openMandis' : 'calculator.openCrops')}
    </ActionLink>
  )
}

function CalculatorForm({ bundle }: { bundle: SettingsBundle }) {
  const { t, i18n } = useTranslation()
  const online = useOnlineStatus()
  const start = () => ({ ...EMPTY, mandiId: bundle.mandis.find((m) => m.isDefault)?.id ?? bundle.mandis[0].id, cropId: bundle.crops[0].id })
  const [v, setV] = useState(start)
  const rules = bundle.settings[bundleKey(v.mandiId, v.cropId)] ?? NO_RULES
  const charges = useChargeLines(rules)
  const [overriding, setOverriding] = useState<ChargeLineResult | null>(null)
  const [addingOneOff, setAddingOneOff] = useState(false)

  const set = (key: keyof typeof EMPTY) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [key]: e.target.value }))
  // Another mandi or crop has other rules: changes to the old lines no longer apply.
  const choose = (key: 'mandiId' | 'cropId') => (e: { target: { value: string } }) => { charges.reset(); set(key)(e) }
  // The actual weight may be typed in quintals. A bag weight typed in bags mode does not apply to it.
  const [weightUnit, setWeightUnit] = useState<WeightUnit>('kg')
  const defaultBagKg = rules.bagWeightDefault?.value
  const actualWeightKg = actualWeightInKg(v.actualWeightKg, weightUnit)
  const bagWeightKg = v.weightMode === 'bags' ? v.bagWeightKg : ''
  const preview = useMemo(() => previewPurchase({ ...v, bagWeightKg, actualWeightKg, addedRuleIds: charges.addedRuleIds, lines: charges.lines }, charges.settings),
    [v, bagWeightKg, actualWeightKg, charges.addedRuleIds, charges.lines, charges.settings])
  /** Actual weight with no bags typed: the full bags the calculation uses. */
  const workedOutBags = v.weightMode === 'actual' && !v.bagCount.trim() ? preview.bagCount?.toFixed() : undefined
  const asOf = formatDateTime(bundle.downloadedAt)

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('calculator.title')}
        description={t('calculator.description')}
        context={
          <span className="flex flex-wrap items-center gap-2 text-sm">
            <Badge tone={online ? 'success' : 'warning'}>
              {online ? <Wifi className="size-3.5" aria-hidden="true" /> : <CloudOff className="size-3.5" aria-hidden="true" />}
              {online ? t('calculator.online') : t('calculator.offline')}
            </Badge>
            <span className="text-ink-secondary">{t('calculator.settingsAsOf', { datetime: asOf })}</span>
          </span>
        }
      />

      <p className={cn('flex items-start gap-2 rounded-md border px-4 py-3 text-sm',
        online ? 'border-line bg-surface text-ink-secondary' : 'border-warning/40 bg-warning-subtle text-warning-ink')} role="status">
        <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
        <span>
          {online ? t('calculator.refreshes') : t('calculator.stale')}{' '}
          <strong className="font-medium">{t('calculator.disclaimer')}</strong>
        </span>
      </p>

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_420px]">
        <Panel>
          <PanelHeader title={t('newPurchase.sections.weight')} />
          <PanelBody className="space-y-4">
            <div className="grid gap-4 md:grid-cols-2">
              <Field label={t('newPurchase.fields.mandi')}>
                <Select value={v.mandiId} onChange={choose('mandiId')}>
                  {bundle.mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
                </Select>
              </Field>
              <Field label={t('newPurchase.fields.crop')}>
                <Select value={v.cropId} onChange={choose('cropId')}>
                  {bundle.crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
                </Select>
              </Field>
            </div>

            <fieldset>
              <legend className="mb-1.5 text-label font-medium text-ink">{t('newPurchase.fields.weightMode')}</legend>
              <div className="inline-flex rounded-md border border-line p-0.5" role="radiogroup">
                {(['bags', 'actual'] as const).map((mode) => (
                  <label key={mode} className={cn('cursor-pointer rounded px-3 py-1.5 text-sm has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-focus',
                    v.weightMode === mode ? 'bg-primary-subtle font-medium text-primary' : 'text-ink-secondary hover:text-ink')}>
                    <input type="radio" name="weightMode" value={mode} checked={v.weightMode === mode} onChange={set('weightMode')} className="sr-only" />
                    {t(mode === 'bags' ? 'newPurchase.fields.modeBags' : 'newPurchase.fields.modeActual')}
                  </label>
                ))}
              </div>
            </fieldset>

            <div className={cn('grid gap-4', v.weightMode === 'bags' ? 'sm:grid-cols-2 lg:grid-cols-4' : 'sm:grid-cols-2')}>
              {v.weightMode === 'actual' && (
                <>
                  <Field label={t('newPurchase.fields.actualWeight')}
                    helper={weightUnit === 'quintal' && preview.grossWeight ? t('newPurchase.fields.actualWeightInKg', { weight: formatKg(actualWeightKg, t('common.kg')) }) : undefined}>
                    <Input inputMode="decimal" unit={t(weightUnit === 'kg' ? 'common.kg' : 'common.qtl')} value={v.actualWeightKg} onChange={set('actualWeightKg')} />
                  </Field>
                  <Field label={t('newPurchase.fields.actualWeightUnit')}>
                    <Select value={weightUnit} onChange={(e) => setWeightUnit(e.target.value as WeightUnit)}>
                      <option value="kg">{t('common.kg')}</option>
                      <option value="quintal">{t('common.qtl')}</option>
                    </Select>
                  </Field>
                </>
              )}
              <Field label={t('newPurchase.fields.bagCount')}
                helper={workedOutBags ? t('newPurchase.fields.bagCountSuggested', { bagWeight: formatKg(preview.bagWeight!.value, t('common.kg')) }) : undefined}>
                <Input inputMode="numeric" unit={t('common.bags')} placeholder={workedOutBags} value={v.bagCount} onChange={set('bagCount')} autoFocus />
              </Field>
              {v.weightMode === 'bags' && (
                <Field label={t('newPurchase.fields.bagWeight')}
                  helper={preview.bagWeight ? t(`newPurchase.fields.bagWeightSource.${preview.bagWeight.source}`) : undefined}>
                  <Input inputMode="decimal" unit={t('common.kg')} placeholder={defaultBagKg} value={v.bagWeightKg} onChange={set('bagWeightKg')} />
                </Field>
              )}
              {v.weightMode === 'bags' && (
                <Field label={t('newPurchase.fields.extraWeight')} helper={partBagHelperText(charges.settings.partBag, t)}>
                  <Input inputMode="decimal" unit={t('common.kg')} placeholder="0" value={v.extraWeightKg} onChange={set('extraWeightKg')} />
                </Field>
              )}
              <Field label={t('newPurchase.fields.vehicles')}>
                <Input inputMode="numeric" value={v.vehicleCount} onChange={set('vehicleCount')} />
              </Field>
            </div>

            <div className="grid gap-4 md:grid-cols-3">
              <Field label={t('newPurchase.fields.rate')} className="md:col-span-2">
                <Input inputMode="decimal" unit={`₹ ${v.rateUnit === 'per_quintal' ? t('common.perQtl') : t('common.perKg')}`} value={v.rate} onChange={set('rate')} />
              </Field>
              <Field label={t('newPurchase.fields.rateUnit')}>
                <Select value={v.rateUnit} onChange={set('rateUnit')}>
                  <option value="per_quintal">₹ {t('common.perQtl')}</option>
                  <option value="per_kg">₹ {t('common.perKg')}</option>
                </Select>
              </Field>
            </div>
          </PanelBody>
        </Panel>

        <CalculationPanel
          preview={preview}
          settings={charges.settings}
          rate={v.rate && DECIMAL.test(v.rate) ? v.rate : undefined}
          rateUnit={v.rateUnit}
          bagCount={preview.bagCount?.toFixed()}
          optionalRules={charges.optionalRules}
          onOverride={setOverriding}
          onToggleRemove={charges.toggleRemove}
          onAdd={charges.addOptional}
          onAddOneOff={() => setAddingOneOff(true)}
          note={t('calculator.panelNote')}
          actions={
            <Button variant="secondary" onClick={() => { setV(start()); setWeightUnit('kg'); charges.reset() }}>
              <RotateCcw aria-hidden="true" />{t('calculator.clear')}
            </Button>
          }
        />
      </div>

      <OverrideDialog
        line={overriding}
        name={overriding ? pickName({ name_en: overriding.rule.nameEn, name_hi: overriding.rule.nameHi }, i18n.language) : ''}
        onClose={() => setOverriding(null)}
        onApply={(amount, reason) => overriding && charges.override(overriding.rule.id, amount, reason)}
      />
      <OneOffChargeDialog open={addingOneOff} onOpenChange={setAddingOneOff} onAdd={charges.addOneOff} />
    </div>
  )
}
