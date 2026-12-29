import { useMemo, useState, type ReactNode } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowLeft, Building2, ChevronDown, FileText } from 'lucide-react'
import Decimal from 'decimal.js'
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
import { formatDate, formatKg, formatQtl, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { errorText } from '@/services/api/errorText'
import { newActionKey } from '@/services/api/client'
import { saleSamples } from '@/mocks/data'
import { ClientPicker } from '@/features/clients/components/ClientPicker'
import { useFirmMandis, useMandiRules } from '@/features/settings/mandis'
import { useCrops } from '@/features/settings/crops'
import { useGodowns } from '@/features/stock/godowns'
import { useMoneyAccounts } from '@/features/cash-bank/moneyAccounts'
import { businessToday } from '@/features/purchases/purchases'
import { useChargeLines } from '@/features/purchases/calculation/useChargeLines'
import type { ChargeLineResult } from '@/features/purchases/calculation/purchaseCalculation'
import { OverrideDialog } from '@/features/purchases/components/OverrideDialog'
import { OneOffChargeDialog } from '@/features/purchases/components/OneOffChargeDialog'
import { StickySummaryBar } from '@/components/data-display/StickySummaryBar'
import { previewSale, type SaleSettings, type SaleStock } from './calculation/saleCalculation'
import { SaleCalculationPanel } from './components/SaleCalculationPanel'
import { salesApi, useSale, useSaleContext, type SaleForm, type SaleRecord } from './sales'

const DECIMAL = /^\d+(\.\d+)?$/
const NO_CHARGES: SaleSettings = { charges: [] }

type Values = Omit<SaleForm, 'quantityKg'> & { quantity: string; quantityUnit: 'kg' | 'qtl' }

/**
 * New sale, or a saved draft opened again (/sales/:id/edit) - guideline 8.9, PRD 14. Stock
 * availability is shown before the quantity; a sale larger than the godown holds cannot be
 * confirmed (PRD 11.6, 14.5). Confirming reduces stock and creates a receivable, but does not
 * change cash or bank.
 */
export function NewSalePage() {
  const { id } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const draft = useSale(firm.id, id)

  if (!id) return <SaleEditor />
  if (draft.isPending) return <div className="space-y-6"><PageHeader title={t('newSale.editTitle')} /><RecordSkeleton /></div>
  if (draft.isError || !draft.data.editable) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('newSale.editTitle')} />
        <Panel><EmptyState icon={FileText} message={draft.isError ? errorText(t, draft.error) : t('newSale.notEditable')}
          action={<ActionLink to={`/sales/${id}`} className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</ActionLink>} /></Panel>
      </div>
    )
  }
  return <SaleEditor key={draft.data.id} draft={draft.data} />
}

function SaleEditor({ draft }: { draft?: SaleRecord }) {
  const { t, i18n } = useTranslation()
  const { firm, can } = useFirm()
  const [params] = useSearchParams()
  const sample = draft || USE_BACKEND ? undefined : saleSamples[params.get('sample') ?? '']   // design preview only (src/mocks)

  const mandiList = useFirmMandis(firm.id).data?.mandis ?? []
  const cropList = (useCrops(firm.id).data?.crops ?? []).filter((c) => c.isActive || c.id === draft?.crop?.id)
  const godownList = (useGodowns(firm.id).data?.godowns ?? []).filter((g) => g.isActive || g.id === draft?.godown?.id)
  const accounts = (useMoneyAccounts(firm.id).data ?? []).filter((a) => a.isActive)

  const [v, setV] = useState<Values>(() => draft ? {
    date: draft.date, clientId: draft.client?.id ?? '', cropId: draft.crop?.id ?? '', godownId: draft.godown?.id ?? '',
    mandiId: draft.mandi?.id ?? '', quantity: draft.quantityKg, quantityUnit: 'kg', rate: draft.rate, rateUnit: draft.rateUnit,
    bagCount: draft.bagCount, vehicleNo: draft.details.vehicleNo, clientRef: draft.details.clientRef, notes: draft.details.notes,
  } : {
    date: businessToday(), clientId: sample?.clientId ?? params.get('client') ?? '', cropId: sample?.cropId ?? '', godownId: sample?.godownId ?? '',
    mandiId: '', quantity: sample?.quantity ?? '', quantityUnit: 'kg', rate: sample?.rate ?? '', rateUnit: 'per_quintal',
    bagCount: '', vehicleNo: '', clientRef: '', notes: '',
  })
  const [touched, setTouched] = useState<Record<string, boolean>>({})
  const [edited, setEdited] = useState(Boolean(sample))
  // Until the user picks one, a new sale takes the firm's default mandi and godown (not a change by the user).
  const [picked, setPicked] = useState({ mandiId: Boolean(draft), godownId: Boolean(draft || sample) })
  const set = (key: keyof Values) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [key]: e.target.value }))
    if (key === 'mandiId' || key === 'godownId') setPicked((p) => ({ ...p, [key]: true }))
    setEdited(true)
  }
  const blur = (key: string) => () => setTouched((s) => ({ ...s, [key]: true }))

  const defaultMandi = mandiList.find((m) => m.isDefault)?.id ?? mandiList[0]?.id
  const defaultGodown = godownList.find((g) => g.isDefault && g.isActive)?.id
  const mandiId = picked.mandiId ? v.mandiId : (defaultMandi ?? '')
  const godownId = picked.godownId ? v.godownId : (defaultGodown ?? '')

  // A mandi loads its sale charges (PRD 14.2); without one, only one-off lines. The stock is the godown + crop's now.
  const context = useSaleContext(firm.id, mandiId, v.cropId, godownId, v.date)
  const categories = (useMandiRules(firm.id, (mandiId || defaultMandi) || undefined).data?.expenseCategories ?? [])
    .filter((c) => c.isActive).map((c) => ({ id: c.id, systemKey: c.systemKey, name: c.name_en }))
  const charges = useChargeLines(context.data?.settings ?? NO_CHARGES, draft?.choices && {
    lines: draft.choices.lines, addedRuleIds: draft.choices.addedRuleIds, oneOffs: draft.choices.oneOffs,
  })
  const [overriding, setOverriding] = useState<ChargeLineResult | null>(null)
  const [addingOneOff, setAddingOneOff] = useState(false)
  const [tried, setTried] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [expensePaidFrom, setExpensePaidFrom] = useState('unpaid')
  const [draftId, setDraftId] = useState<string | null>(draft?.id ?? null)
  // One key each for creating this draft and confirming it: a double tap or retry saves once.
  const [createKey] = useState(newActionKey)
  const [confirmKey] = useState(newActionKey)
  const [busy, setBusy] = useState(false)

  const stock: SaleStock | null = sample
    ? { availableKg: sample.stock.availableKg, avgCostPerKg: sample.stock.avgCostPerKg,
        valueRs: new Decimal(sample.stock.availableKg).times(sample.stock.avgCostPerKg).toFixed(2) }
    : context.data?.stock ?? null
  const availableKg = stock ? new Decimal(stock.availableKg) : null
  const avgCost = stock ? new Decimal(stock.avgCostPerKg) : null
  const awaitingKg = context.data?.awaitingKg ?? null

  const quantityKg = DECIMAL.test(v.quantity.trim()) ? new Decimal(v.quantity.trim()).times(v.quantityUnit === 'qtl' ? 100 : 1).toString() : ''
  const preview = useMemo(() => previewSale({
    quantityKg, rate: v.rate, rateUnit: v.rateUnit, bagCount: v.bagCount, stock, addedRuleIds: charges.addedRuleIds, lines: charges.lines,
  }, charges.settings), [quantityKg, v.rate, v.rateUnit, v.bagCount, stock?.availableKg, stock?.avgCostPerKg, stock?.valueRs, charges.addedRuleIds, charges.lines, charges.settings]) // eslint-disable-line react-hooks/exhaustive-deps -- stock is compared by its values

  const { leave, dialog: unsavedDialog } = useUnsavedGuard(edited || charges.changed)

  const locked = Boolean(firm.lockDate && v.date && v.date <= firm.lockDate)
  const errors: Record<string, string | undefined> = {
    date: !v.date ? t('newSale.required') : locked ? t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate!) }) : undefined,
    clientId: !v.clientId ? t('newSale.required') : undefined,
    cropId: !v.cropId ? t('newSale.required') : undefined,
    godownId: !godownId ? t('newSale.required') : undefined,
    quantity: !v.quantity ? t('newSale.missing.quantity') : !DECIMAL.test(v.quantity.trim()) || preview.missing.includes('quantity') ? t('common.invalidNumber') : undefined,
    rate: !v.rate ? t('newSale.missing.rate') : !DECIMAL.test(v.rate.trim()) || preview.missing.includes('rate') ? t('common.invalidNumber') : undefined,
    bagCount: v.bagCount && !/^\d+$/.test(v.bagCount.trim()) ? t('common.invalidNumber') : undefined,
  }
  const show = (k: string) => (tried || touched[k] ? errors[k] : undefined)
  const canConfirm = Object.values(errors).every((e) => !e) && preview.netReceivable !== null && preview.costOfGoods !== null
    && !preview.insufficientStock && !preview.netReceivable.isNegative()
  // A draft may be incomplete, but what it has must be well formed.
  const formatOk = !errors.bagCount && (!v.quantity || DECIMAL.test(v.quantity.trim())) && (!v.rate || DECIMAL.test(v.rate.trim()))
  const canSaveDraft = !!v.date && !locked && formatOk

  const crop = cropList.find((c) => c.id === v.cropId)
  const godown = godownList.find((g) => g.id === godownId)
  const kg = t('common.kg')

  const form = (): SaleForm => ({
    date: v.date, clientId: v.clientId, cropId: v.cropId, godownId, mandiId, quantityKg,
    rate: v.rate.trim(), rateUnit: v.rateUnit, bagCount: v.bagCount, vehicleNo: v.vehicleNo, clientRef: v.clientRef, notes: v.notes,
  })
  const choices = () => ({ addedRuleIds: charges.addedRuleIds, oneOffs: charges.oneOffs, lines: charges.lines })

  /** Save the draft (create or change); keeps its id so a retry changes the same draft. */
  const saveDraft = async () => {
    const saved = await salesApi.save(firm.id, draftId, form(), choices(), createKey)
    setDraftId(saved.id)
    return saved
  }

  const onSaveDraft = async () => {
    setTried(true)
    if (!canSaveDraft || busy) return
    setBusy(true)
    try {
      await saveDraft()
      leave('/sales', t(USE_BACKEND ? 'newSale.savedDraft' : 'newSale.draftSaved'))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setBusy(false)
    }
  }

  const onConfirm = async () => {
    if (!preview.netReceivable || busy) return
    setBusy(true)
    try {
      const saved = await saveDraft()
      const confirmed = await salesApi.confirm(firm.id, saved.id, {
        expectedNetReceivable: preview.netReceivable.toFixed(2),
        expenseAccountId: expensePaidFrom === 'unpaid' ? null : expensePaidFrom,
      }, confirmKey)
      setReviewing(false)
      if (USE_BACKEND) leave(`/sales/${confirmed.id}`, t('newSale.confirmedNo', { billNo: confirmed.saleNo }))
      else leave('/sales', t('newSale.confirmed'))
    } catch (error) {
      setReviewing(false)
      toast.error(errorText(t, error))
      void context.refetch()
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={draft ? t('newSale.editTitle') : t('newSale.title')}
        context={
          <span className="inline-flex items-center gap-1.5 rounded-md border border-line bg-surface px-2.5 py-1 text-sm text-ink">
            <Building2 className="size-4 text-primary" aria-hidden="true" />{t('newPurchase.firmContext', { firm: firm.name })}
          </span>
        }
        actions={<ActionLink to="/sales" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('common.back')}</ActionLink>}
      />

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_420px]">
        <div className="space-y-6">
          <Panel>
            <PanelHeader title={t('newSale.sections.details')} />
            <PanelBody className="grid gap-4 md:grid-cols-2">
              <Field label={t('newSale.fields.date')} required error={show('date')}>
                <Input type="date" value={v.date} onChange={set('date')} onBlur={blur('date')} />
              </Field>
              <Field label={t('newSale.fields.client')} required error={show('clientId')}>
                <ClientPicker value={v.clientId} onChange={(cid) => { setV((s) => ({ ...s, clientId: cid })); setEdited(true); setTouched((s) => ({ ...s, clientId: true })) }} />
              </Field>
              <Field label={t('newSale.fields.crop')} required error={show('cropId')}>
                <Select value={v.cropId} onChange={set('cropId')} onBlur={blur('cropId')}>
                  <option value="" disabled>–</option>
                  {cropList.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
                </Select>
              </Field>
              <Field label={t('newSale.fields.godown')} required helper={t('newSale.fields.godownHelper')} error={show('godownId')}>
                <Select value={godownId} onChange={set('godownId')} onBlur={blur('godownId')}>
                  <option value="" disabled>–</option>
                  {godownList.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
                </Select>
              </Field>
            </PanelBody>
          </Panel>

          {/* Guideline 8.9 step 2: stock availability before the quantity */}
          <Panel>
            <PanelHeader title={t('newSale.sections.stock')} />
            <PanelBody className="grid gap-4 sm:grid-cols-3">
              <Fact label={t('newSale.stock.available', { godown: godown?.name ?? '–' })}
                value={availableKg ? formatKg(availableKg, kg) : '–'} note={availableKg ? formatQtl(availableKg, t('common.qtl')) : undefined} />
              <Fact label={t('newSale.stock.avgCost')} value={availableKg?.gt(0) && avgCost ? `${formatRupees(avgCost)}/${kg}` : '–'} />
              <Fact label={t('newSale.stock.notReceived')} value={awaitingKg?.gt(0) ? formatKg(awaitingKg, kg) : t('newSale.stock.none')}
                note={awaitingKg?.gt(0) ? t('newSale.stock.notReceivedNote') : undefined} />
            </PanelBody>
            {preview.insufficientStock && availableKg && (
              <p role="alert" className="flex items-start gap-2 border-t border-line bg-danger-subtle px-5 py-3 text-sm text-danger">
                <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
                {t('newSale.stock.insufficient', { available: formatKg(availableKg, kg), godown: godown?.name ?? '' })}
              </p>
            )}
          </Panel>

          <Panel>
            <PanelHeader title={t('newSale.sections.quantity')} />
            <PanelBody className="space-y-4">
              <div className="grid gap-4 md:grid-cols-3">
                <Field label={t('newSale.fields.quantity')} required error={show('quantity')} className="md:col-span-2">
                  <Input inputMode="decimal" unit={v.quantityUnit === 'kg' ? kg : t('common.qtl')} value={v.quantity} onChange={set('quantity')} onBlur={blur('quantity')} />
                </Field>
                <Field label={t('newSale.fields.quantityUnit')}>
                  <Select value={v.quantityUnit} onChange={set('quantityUnit')}>
                    <option value="kg">{kg}</option>
                    <option value="qtl">{t('common.qtl')}</option>
                  </Select>
                </Field>
              </div>
              <div className="grid gap-4 md:grid-cols-3">
                <Field label={t('newSale.fields.rate')} required error={show('rate')}>
                  <Input inputMode="decimal" unit={`₹ ${v.rateUnit === 'per_quintal' ? t('common.perQtl') : t('common.perKg')}`} value={v.rate} onChange={set('rate')} onBlur={blur('rate')} />
                </Field>
                <Field label={t('newSale.fields.rateUnit')} required>
                  <Select value={v.rateUnit} onChange={set('rateUnit')}>
                    <option value="per_quintal">₹ {t('common.perQtl')}</option>
                    <option value="per_kg">₹ {t('common.perKg')}</option>
                  </Select>
                </Field>
                <Field label={t('newSale.fields.bags')} error={show('bagCount')}>
                  <Input inputMode="numeric" unit={t('common.bags')} value={v.bagCount} onChange={set('bagCount')} onBlur={blur('bagCount')} />
                </Field>
              </div>
            </PanelBody>
          </Panel>

          <Panel>
            <details className="group" open={Boolean(draft && (draft.details.vehicleNo || draft.details.clientRef || draft.details.notes))}>
              <summary className="flex cursor-pointer list-none items-center justify-between px-5 py-4 [&::-webkit-details-marker]:hidden">
                <span className="text-base font-semibold text-ink">{t('newSale.sections.additional')}</span>
                <ChevronDown className="size-4 text-ink-secondary transition-transform group-open:rotate-180" aria-hidden="true" />
              </summary>
              <div className="grid gap-4 border-t border-line p-5 md:grid-cols-2">
                <Field label={t('newSale.fields.mandi')}>
                  <Select value={mandiId} onChange={set('mandiId')}>
                    <option value="">–</option>
                    {mandiList.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
                  </Select>
                </Field>
                <Field label={t('newSale.fields.vehicleNo')}><Input value={v.vehicleNo} onChange={set('vehicleNo')} /></Field>
                <Field label={t('newSale.fields.clientRef')}><Input value={v.clientRef} onChange={set('clientRef')} /></Field>
                <Field label={t('newSale.fields.notes')} className="md:col-span-2">
                  <textarea rows={3} className="w-full rounded-md border border-line bg-surface px-3 py-2 text-sm" value={v.notes} onChange={set('notes')} />
                </Field>
              </div>
            </details>
          </Panel>
        </div>

        <SaleCalculationPanel
          id="sale-calculation"
          preview={preview}
          rate={DECIMAL.test(v.rate) ? v.rate : undefined}
          rateUnit={v.rateUnit}
          avgCostPerKg={availableKg?.gt(0) && avgCost ? avgCost : undefined}
          optionalRules={charges.optionalRules}
          onOverride={setOverriding}
          onToggleRemove={charges.toggleRemove}
          canOverride={can('sale.override_charge')}
          onAdd={charges.addOptional}
          onAddOneOff={() => setAddingOneOff(true)}
          actions={
            <>
              {context.isPending && <p role="status" className="mr-auto self-center text-xs text-ink-secondary">{t('newSale.loadingSettings')}</p>}
              {tried && !canConfirm && <p role="alert" className="mr-auto self-center text-xs font-medium text-danger">{t('newSale.fixErrors')}</p>}
              <Button variant="secondary" disabled={busy} onClick={() => void onSaveDraft()}>{t('newSale.saveDraft')}</Button>
              {can('sale.confirm') && <Button disabled={busy || preview.insufficientStock} onClick={() => { setTried(true); if (canConfirm) setReviewing(true) }}>{t('newSale.confirm')}</Button>}
            </>
          }
        />
      </div>

      <StickySummaryBar
        targetId="sale-calculation"
        label={t('newSale.calc.receivable')}
        value={preview.netReceivable ? formatRupees(preview.netReceivable) : '–'}
      />

      <OverrideDialog
        line={overriding}
        name={overriding ? pickName({ name_en: overriding.rule.nameEn, name_hi: overriding.rule.nameHi }, i18n.language) : ''}
        onClose={() => setOverriding(null)}
        onApply={(amount, reason) => overriding && charges.override(overriding.rule.id, amount, reason)}
      />
      <OneOffChargeDialog open={addingOneOff} onOpenChange={setAddingOneOff} onAdd={charges.addOneOff} sale
        categories={categories.length > 0 ? categories : undefined} />

      <Dialog
        open={reviewing}
        onOpenChange={(o) => !busy && setReviewing(o)}
        title={t('newSale.confirmTitle')}
        description={t('newSale.confirmBody')}
        footer={
          <>
            <Button variant="secondary" disabled={busy} onClick={() => setReviewing(false)}>{t('common.back')}</Button>
            <Button disabled={busy} onClick={() => void onConfirm()}>{t('newSale.confirm')}</Button>
          </>
        }
      >
        {preview.netReceivable && preview.quantityKg && preview.costOfGoods && (
          <div className="space-y-4">
            <p className="text-sm font-semibold text-ink">{t('newSale.effects.title')}</p>
            <ul className="space-y-2 text-sm text-ink">
              <Effect>{t('newSale.effects.billNo')}</Effect>
              <Effect>{t('newSale.effects.stock', { qty: formatKg(preview.quantityKg, kg), crop: crop ? pickName(crop, i18n.language) : '', godown: godown?.name ?? '', cost: formatRupees(preview.costOfGoods) })}</Effect>
              <Effect>{t('newSale.effects.receivable', { amount: formatRupees(preview.netReceivable) })}</Effect>
              <Effect>{t('newSale.effects.advance')}</Effect>
              {preview.firmChargesTotal.gt(0) && <Effect>{t('newSale.effects.expenses', { amount: formatRupees(preview.firmChargesTotal) })}</Effect>}
              <Effect muted>{t('newSale.effects.noCash')}</Effect>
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

function Fact({ label, value, note }: { label: string; value: string; note?: string }) {
  return (
    <div>
      <p className="text-xs text-ink-secondary">{label}</p>
      <p className="tabular mt-0.5 text-lg font-semibold text-ink">{value}</p>
      {note && <p className="tabular text-xs text-ink-secondary">{note}</p>}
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
