import { useMemo, useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowLeft, Building2, ChevronDown } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatQtl, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, defaultGodownId, defaultMandiId, godowns, mandis, moneyAccounts, saleSamples, saleSettings, TODAY } from '@/mocks/data'
import { stockOf } from '@/mocks/stock'
import { purchases } from '@/mocks/transactions'
import { ClientPicker } from '@/features/clients/components/ClientPicker'
import { useChargeLines } from '@/features/purchases/calculation/useChargeLines'
import type { ChargeLineResult } from '@/features/purchases/calculation/purchaseCalculation'
import { OverrideDialog } from '@/features/purchases/components/OverrideDialog'
import { OneOffChargeDialog } from '@/features/purchases/components/OneOffChargeDialog'
import { previewSale, type SaleSettings } from './calculation/saleCalculation'
import { SaleCalculationPanel } from './components/SaleCalculationPanel'
import { StickySummaryBar } from '@/components/data-display/StickySummaryBar'

const DECIMAL = /^\d+(\.\d+)?$/
const NO_CHARGES: SaleSettings = { charges: [] }

/**
 * New sale - guideline 8.9, PRD 14. Stock availability is shown before the quantity; a sale
 * larger than the available stock cannot be confirmed (PRD 11.6, 14.5). Confirming reduces stock
 * and creates a receivable, but does not change cash or bank.
 */
export function NewSalePage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [params] = useSearchParams()
  const sample = saleSamples[params.get('sample') ?? '']   // design preview only (src/mocks)

  const [v, setV] = useState({
    date: TODAY, clientId: sample?.clientId ?? params.get('client') ?? '', cropId: sample?.cropId ?? 'c1', godownId: sample?.godownId ?? defaultGodownId,
    quantity: sample?.quantity ?? '', quantityUnit: 'kg' as 'kg' | 'qtl', rate: sample?.rate ?? '', rateUnit: 'per_quintal' as 'per_quintal' | 'per_kg',
    bagCount: '', mandiId: defaultMandiId, vehicleNo: '', clientRef: '', notes: '',
  })
  const [touched, setTouched] = useState<Record<string, boolean>>({})
  const [edited, setEdited] = useState(Boolean(sample))
  const set = (key: keyof typeof v) => (e: { target: { value: string } }) => { setV((s) => ({ ...s, [key]: e.target.value })); setEdited(true) }
  const blur = (key: string) => () => setTouched((s) => ({ ...s, [key]: true }))

  // A mandi loads its sale charges (PRD 14.2); without one, only one-off lines.
  const base = useMemo(() => (v.mandiId ? saleSettings : NO_CHARGES), [v.mandiId])
  const charges = useChargeLines(base)
  const [overriding, setOverriding] = useState<ChargeLineResult | null>(null)
  const [addingOneOff, setAddingOneOff] = useState(false)
  const [tried, setTried] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [expensePaidFrom, setExpensePaidFrom] = useState('unpaid')

  const stock = sample
    ? { availableKg: new Decimal(sample.stock.availableKg), avgCostPerKg: new Decimal(sample.stock.avgCostPerKg) }
    : stockOf(v.godownId, v.cropId)
  const quantityKg = DECIMAL.test(v.quantity.trim()) ? new Decimal(v.quantity.trim()).times(v.quantityUnit === 'qtl' ? 100 : 1).toString() : ''
  const preview = useMemo(() => previewSale({
    quantityKg, rate: v.rate, rateUnit: v.rateUnit, bagCount: v.bagCount, stock, addedRuleIds: charges.addedRuleIds, lines: charges.lines,
  }, charges.settings), [quantityKg, v.rate, v.rateUnit, v.bagCount, stock.availableKg, stock.avgCostPerKg, charges.addedRuleIds, charges.lines, charges.settings]) // eslint-disable-line react-hooks/exhaustive-deps -- stock is derived from the values listed

  const { leave, dialog: unsavedDialog } = useUnsavedGuard(edited || charges.changed)

  // Purchased but not yet received (on_receipt firms): shown separately, cannot be sold (PRD 11.2)
  const notReceived = purchases.filter((p) => p.status === 'confirmed' && p.cropId === v.cropId && p.stockStatus !== 'received')
    .reduce((s, p) => s.plus(p.netWeightKg), new Decimal(0))

  const locked = Boolean(firm.lockDate && v.date <= firm.lockDate)
  const errors: Record<string, string | undefined> = {
    date: !v.date ? t('newSale.required') : locked ? t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate!) }) : undefined,
    clientId: !v.clientId ? t('newSale.required') : undefined,
    quantity: !v.quantity ? t('newSale.missing.quantity') : !DECIMAL.test(v.quantity.trim()) ? t('common.invalidNumber') : undefined,
    rate: !v.rate ? t('newSale.missing.rate') : !DECIMAL.test(v.rate.trim()) ? t('common.invalidNumber') : undefined,
  }
  const show = (k: string) => (tried || touched[k] ? errors[k] : undefined)
  const canConfirm = Object.values(errors).every((e) => !e) && preview.netReceivable !== null && !preview.insufficientStock

  const crop = crops.find((c) => c.id === v.cropId)!
  const godown = godowns.find((g) => g.id === v.godownId)!
  const kg = t('common.kg')

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('newSale.title')}
        context={
          <span className="inline-flex items-center gap-1.5 rounded-md border border-line bg-surface px-2.5 py-1 text-sm text-ink">
            <Building2 className="size-4 text-primary" aria-hidden="true" />{t('newPurchase.firmContext', { firm: firm.name })}
          </span>
        }
        actions={<Link to="/sales" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('common.back')}</Link>}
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
                <ClientPicker value={v.clientId} onChange={(id) => { setV((s) => ({ ...s, clientId: id })); setEdited(true); setTouched((s) => ({ ...s, clientId: true })) }} />
              </Field>
              <Field label={t('newSale.fields.crop')} required>
                <Select value={v.cropId} onChange={set('cropId')}>
                  {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
                </Select>
              </Field>
              <Field label={t('newSale.fields.godown')} required helper={t('newSale.fields.godownHelper')}>
                <Select value={v.godownId} onChange={set('godownId')}>
                  {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
                </Select>
              </Field>
            </PanelBody>
          </Panel>

          {/* Guideline 8.9 step 2: stock availability before the quantity */}
          <Panel>
            <PanelHeader title={t('newSale.sections.stock')} />
            <PanelBody className="grid gap-4 sm:grid-cols-3">
              <Fact label={t('newSale.stock.available', { godown: godown.name_en })}
                value={formatKg(stock.availableKg, kg)} note={formatQtl(stock.availableKg, t('common.qtl'))} />
              <Fact label={t('newSale.stock.avgCost')} value={stock.availableKg.gt(0) ? `${formatRupees(stock.avgCostPerKg)}/${kg}` : '–'} />
              <Fact label={t('newSale.stock.notReceived')} value={notReceived.gt(0) ? formatKg(notReceived, kg) : t('newSale.stock.none')}
                note={notReceived.gt(0) ? t('newSale.stock.notReceivedNote') : undefined} />
            </PanelBody>
            {preview.insufficientStock && (
              <p role="alert" className="flex items-start gap-2 border-t border-line bg-danger-subtle px-5 py-3 text-sm text-danger">
                <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
                {t('newSale.stock.insufficient', { available: formatKg(stock.availableKg, kg), godown: godown.name_en })}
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
                <Field label={t('newSale.fields.bags')}>
                  <Input inputMode="numeric" unit={t('common.bags')} value={v.bagCount} onChange={set('bagCount')} />
                </Field>
              </div>
            </PanelBody>
          </Panel>

          <Panel>
            <details className="group">
              <summary className="flex cursor-pointer list-none items-center justify-between px-5 py-4 [&::-webkit-details-marker]:hidden">
                <span className="text-base font-semibold text-ink">{t('newSale.sections.additional')}</span>
                <ChevronDown className="size-4 text-ink-secondary transition-transform group-open:rotate-180" aria-hidden="true" />
              </summary>
              <div className="grid gap-4 border-t border-line p-5 md:grid-cols-2">
                <Field label={t('newSale.fields.mandi')}>
                  <Select value={v.mandiId} onChange={set('mandiId')}>
                    <option value="">–</option>
                    {mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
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
          avgCostPerKg={stock.availableKg.gt(0) ? stock.avgCostPerKg : undefined}
          optionalRules={charges.optionalRules}
          onOverride={setOverriding}
          onToggleRemove={charges.toggleRemove}
          onAdd={charges.addOptional}
          onAddOneOff={() => setAddingOneOff(true)}
          actions={
            <>
              {tried && !canConfirm && <p role="alert" className="mr-auto self-center text-xs font-medium text-danger">{t('newSale.fixErrors')}</p>}
              <Button variant="secondary" onClick={() => leave('/sales', t('newSale.draftSaved'))}>{t('newSale.saveDraft')}</Button>
              <Button disabled={preview.insufficientStock} onClick={() => { setTried(true); if (canConfirm) setReviewing(true) }}>{t('newSale.confirm')}</Button>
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
      <OneOffChargeDialog open={addingOneOff} onOpenChange={setAddingOneOff} onAdd={charges.addOneOff} sale />

      <Dialog
        open={reviewing}
        onOpenChange={setReviewing}
        title={t('newSale.confirmTitle')}
        description={t('newSale.confirmBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setReviewing(false)}>{t('common.back')}</Button>
            <Button onClick={() => { setReviewing(false); leave('/sales', t('newSale.confirmed')) }}>{t('newSale.confirm')}</Button>
          </>
        }
      >
        {preview.netReceivable && preview.quantityKg && (
          <div className="space-y-4">
            <p className="text-sm font-semibold text-ink">{t('newSale.effects.title')}</p>
            <ul className="space-y-2 text-sm text-ink">
              <Effect>{t('newSale.effects.billNo')}</Effect>
              <Effect>{t('newSale.effects.stock', { qty: formatKg(preview.quantityKg, kg), crop: pickName(crop, i18n.language), godown: godown.name_en, cost: formatRupees(preview.costOfGoods!) })}</Effect>
              <Effect>{t('newSale.effects.receivable', { amount: formatRupees(preview.netReceivable) })}</Effect>
              <Effect>{t('newSale.effects.advance')}</Effect>
              {preview.firmChargesTotal.gt(0) && <Effect>{t('newSale.effects.expenses', { amount: formatRupees(preview.firmChargesTotal) })}</Effect>}
              <Effect muted>{t('newSale.effects.noCash')}</Effect>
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
