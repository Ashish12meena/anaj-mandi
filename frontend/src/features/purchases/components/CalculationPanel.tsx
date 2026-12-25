import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Info, Plus, RotateCcw, SquarePen, X } from 'lucide-react'
import type Decimal from 'decimal.js'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { pickName } from '@/i18n'
import { formatKg, formatNumber, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import type { ChargeLineResult, ChargeRule, PurchasePreview, PurchaseSettings } from '../calculation/purchaseCalculation'
import { chargeBasisText, kgText } from './chargeText'

/**
 * Guideline 7.2: gross weight -> weight deduction -> net weight -> weight for amount ->
 * rate and gross amount -> itemised farmer deductions -> firm-paid charges (separate) ->
 * NET FARMER PAYABLE. Nothing is hidden behind one total.
 */
export function CalculationPanel({ id, preview, settings, rate, rateUnit, bagCount, optionalRules, actions, onOverride, onToggleRemove, canOverride = true, onAdd, onAddOneOff, note }: {
  id?: string
  preview: PurchasePreview
  settings: PurchaseSettings
  rate?: string
  rateUnit: 'per_quintal' | 'per_kg'
  bagCount?: string
  optionalRules: ChargeRule[]
  actions: ReactNode
  onOverride: (line: ChargeLineResult) => void
  onToggleRemove: (line: ChargeLineResult) => void
  /** The person may change or remove a calculated charge. The offline calculator saves nothing: always. */
  canOverride?: boolean
  onAdd: (ruleId: string) => void
  onAddOneOff: () => void
  /** Shown under the title; defaults to the purchase-screen preview note. */
  note?: string
}) {
  const { t, i18n } = useTranslation()
  const kg = t('common.kg')
  const qtl = t('common.qtl')
  const unrounded = (v: { unrounded: Decimal; rounded: boolean } | null, fmt: (d: Decimal) => string) =>
    v?.rounded ? t('newPurchase.calc.unrounded', { value: fmt(v.unrounded) }) : undefined

  const basisText = (line: ChargeLineResult) => chargeBasisText(line, t)

  return (
    <Panel id={id} className="scroll-mt-20 xl:sticky xl:top-20">
      <PanelHeader title={t('newPurchase.sections.calculation')} description={note ?? t('newPurchase.calc.preview')} />

      {!preview.grossWeight ? (
        <p className="flex items-start gap-2 px-5 py-6 text-sm text-ink-secondary">
          <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{t('newPurchase.calc.waiting')}
        </p>
      ) : (
        <dl className="divide-y divide-line">
          <Group>
            {preview.bagWeight && (
              <Row label={t('newPurchase.calc.bagWeight')} value={formatKg(preview.bagWeight.value, kg)}
                note={t(`newPurchase.fields.bagWeightSource.${preview.bagWeight.source}`)} />
            )}
            <Row label={t('newPurchase.calc.grossWeight')} value={formatKg(preview.grossWeight.value, kg)}
              note={bagCount && preview.bagWeight && preview.bagWeight.value.times(bagCount).plus(preview.extraWeight ?? 0).equals(preview.grossWeight.unrounded) ? `${formatNumber(bagCount, 0)} × ${formatKg(preview.bagWeight.value, kg)}${preview.extraWeight ? ` + ${formatKg(preview.extraWeight, kg)}` : ''}` : unrounded(preview.grossWeight, (d) => formatKg(d, kg))} />
            {preview.extraWeight && (
              <Row label={t('newPurchase.partBag.row')} value={preview.partBagCounted ? t('newPurchase.partBag.countsAsBag') : t('newPurchase.partBag.notCounted')}
                note={preview.partBagCounted
                  ? t('newPurchase.partBag.countedNote', { bags: formatNumber(preview.chargeBagCount!, 0) })
                  : t(`newPurchase.partBag.notCountedNote.${settings.partBag?.mode ?? 'never'}`, { kg: kgText(settings.partBag?.minKg) })} />
            )}
            <Row label={t('newPurchase.calc.weightDeduction')} value={`− ${formatKg(preview.weightDeduction!.value, kg)}`}
              note={settings.weightDeductions.map((w) => w.basis === 'per_bag_kg' ? `${w.value} ${kg} × ${bagCount || 0}` : w.basis === 'per_quintal_kg' ? `${w.value} ${kg}/${qtl}` : `${w.value}%`).join(' + ')} />
            <Row strong label={t('newPurchase.calc.netWeight')} value={formatKg(preview.netWeight!.value, kg)}
              note={unrounded(preview.netWeight, (d) => formatKg(d, kg)) ?? formatQtl(preview.netWeight!.value, qtl)} />
            <Row label={t('newPurchase.calc.amountWeight')} value={formatQtl(preview.amountWeight!, qtl)}
              note={t(`newPurchase.calc.amountWeightRule.${settings.amountWeightBasis}`)} />
          </Group>

          <Group>
            <Row strong label={t('newPurchase.calc.grossAmount')} value={preview.grossAmount ? formatRupees(preview.grossAmount.value) : '–'}
              note={rate ? (rateUnit === 'per_quintal'
                ? `${formatQtl(preview.amountWeight!, qtl)} × ${formatRate(rate)}${t('common.perQtl')}`
                : `${formatKg(preview.amountWeight!, kg)} × ${formatRate(rate)}${t('common.perKg')}`) : undefined} />
          </Group>

          <Group title={t('newPurchase.charges.farmer')}>
            {preview.farmerLines.map((line) => (
              <ChargeRow key={line.rule.id} line={line} name={pickName({ name_en: line.rule.nameEn, name_hi: line.rule.nameHi }, i18n.language)}
                basis={basisText(line)} canOverride={canOverride} onOverride={() => onOverride(line)} onToggleRemove={() => onToggleRemove(line)} />
            ))}
            <Row label={t('newPurchase.calc.farmerDeductions')} value={`− ${formatRupees(preview.farmerDeductionsTotal)}`} strong />
            <div>
              <DropdownMenu>
                <DropdownMenuTrigger className="mt-1 inline-flex items-center gap-1.5 text-sm font-medium text-primary hover:underline">
                  <Plus className="size-4" aria-hidden="true" />{t('newPurchase.charges.addOptional')}
                </DropdownMenuTrigger>
                <DropdownMenuContent align="start">
                  {optionalRules.map((r) => (
                    <DropdownMenuItem key={r.id} onSelect={() => onAdd(r.id)}>
                      {pickName({ name_en: r.nameEn, name_hi: r.nameHi }, i18n.language)}
                    </DropdownMenuItem>
                  ))}
                  <DropdownMenuItem onSelect={onAddOneOff}>{t('oneOff.add')}</DropdownMenuItem>
                </DropdownMenuContent>
              </DropdownMenu>
            </div>
          </Group>

          {preview.firmLines.length > 0 && (
            <Group title={t('newPurchase.charges.firm')} note={t('newPurchase.charges.firmNote')}>
              {preview.firmLines.map((line) => (
                <ChargeRow key={line.rule.id} line={line} name={pickName({ name_en: line.rule.nameEn, name_hi: line.rule.nameHi }, i18n.language)}
                  basis={basisText(line)} canOverride={canOverride} onOverride={() => onOverride(line)} onToggleRemove={() => onToggleRemove(line)} />
              ))}
              <Row label={t('newPurchase.calc.firmCharges')} value={formatRupees(preview.firmChargesTotal)} />
            </Group>
          )}

          <div className="bg-primary-subtle px-5 py-4">
            <div className="flex items-baseline justify-between gap-3">
              <dt className="font-semibold text-primary">{t('newPurchase.calc.netPayable')}</dt>
              <dd className="tabular text-kpi font-semibold text-primary">{preview.netPayable ? formatRupees(preview.netPayable.value) : '–'}</dd>
            </div>
            {preview.netPayable?.rounded && (
              <p className="tabular mt-1 text-right text-xs text-ink-secondary">{unrounded(preview.netPayable, (d) => formatRupees(d))}</p>
            )}
          </div>
        </dl>
      )}

      <div className="flex flex-wrap justify-end gap-2 border-t border-line px-5 py-4 max-sm:[&>button]:flex-1">{actions}</div>
    </Panel>
  )
}

export function Group({ title, note, children }: { title?: string; note?: string; children: ReactNode }) {
  return (
    <div className="space-y-2 px-5 py-4">
      {title && (
        <div>
          <p className="text-xs font-semibold tracking-wide text-ink-secondary uppercase">{title}</p>
          {note && <p className="text-xs text-ink-secondary">{note}</p>}
        </div>
      )}
      {children}
    </div>
  )
}

export function Row({ label, value, note, strong }: { label: ReactNode; value: ReactNode; note?: ReactNode; strong?: boolean }) {
  return (
    <div className="flex items-baseline justify-between gap-3">
      <dt className={cn('text-sm', strong ? 'font-semibold text-ink' : 'text-ink')}>
        {label}
        {note && <span className="tabular block text-xs font-normal text-ink-secondary">{note}</span>}
      </dt>
      <dd className={cn('tabular shrink-0 text-right text-sm', strong ? 'font-semibold text-ink' : 'text-ink')}>{value}</dd>
    </div>
  )
}

export function ChargeRow({ line, name, basis, canOverride = true, onOverride, onToggleRemove }: {
  line: ChargeLineResult
  name: string
  basis: string
  canOverride?: boolean
  onOverride: () => void
  onToggleRemove: () => void
}) {
  const { t } = useTranslation()
  const typed = Boolean(line.rule.oneOff)
  // Taking off a line the person added, or going back to the calculated charge, is not an override.
  const canRemove = canOverride || typed || !line.rule.autoApply || line.removed
  return (
    <div className="rounded-md border border-line px-3 py-2">
      <div className="flex items-baseline justify-between gap-3">
        <dt className={cn('min-w-0 text-sm font-medium', line.removed ? 'text-ink-secondary line-through' : 'text-ink')}>{name}</dt>
        <dd className={cn('tabular shrink-0 text-right text-sm font-medium', line.removed && 'text-ink-secondary line-through')}>
          {formatRupees(line.final)}
        </dd>
      </div>
      <div className="mt-0.5 flex flex-wrap items-center justify-between gap-x-3 gap-y-1">
        <span className="tabular text-xs text-ink-secondary">
          {basis}
          {line.overridden && <> · <span className="line-through">{t('newPurchase.charges.calculated', { amount: formatRupees(line.calculated.value) })}</span></>}
        </span>
        <span className="ml-auto flex gap-1">
          {!line.removed && (canOverride || typed) && (
            <Button size="sm" variant="ghost" className="h-7 px-2 text-xs" onClick={onOverride}>
              <SquarePen aria-hidden="true" />{t('newPurchase.charges.override')}
            </Button>
          )}
          {canRemove && <Button size="sm" variant="ghost" className="h-7 px-2 text-xs" onClick={onToggleRemove}>
            {line.removed ? <><RotateCcw aria-hidden="true" />{t('newPurchase.charges.restore')}</> : <><X aria-hidden="true" />{t('newPurchase.charges.remove')}</>}
          </Button>}
        </span>
      </div>
      {(line.removed || line.overridden) && (
        <div className="mt-1.5">
          {line.removed && <Badge tone="neutral">{t('newPurchase.charges.removed')}</Badge>}
          {line.overridden && <Badge tone="warning">{t('newPurchase.charges.overridden', { reason: line.overrideReason })}</Badge>}
        </div>
      )}
    </div>
  )
}
