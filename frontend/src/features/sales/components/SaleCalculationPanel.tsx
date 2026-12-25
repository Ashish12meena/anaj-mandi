import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Info, Plus } from 'lucide-react'
import type Decimal from 'decimal.js'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { pickName } from '@/i18n'
import { formatKg, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { ChargeRow, Group, Row } from '@/features/purchases/components/CalculationPanel'
import { chargeBasisText } from '@/features/purchases/components/chargeText'
import type { ChargeLineResult, ChargeRule } from '@/features/purchases/calculation/purchaseCalculation'
import type { SalePreview } from '../calculation/saleCalculation'

/**
 * Guideline 7.3: quantity and rate -> gross -> deductions from the client bill -> NET CLIENT
 * RECEIVABLE -> cost of goods -> firm-paid -> SALE MARGIN -> stock left. "Other party" lines are
 * shown for information with no money effect (PRD 14.3).
 */
export function SaleCalculationPanel({ id, preview, rate, rateUnit, avgCostPerKg, optionalRules, actions, onOverride, onToggleRemove, canOverride, onAdd, onAddOneOff }: {
  id?: string
  preview: SalePreview
  rate?: string
  rateUnit: 'per_quintal' | 'per_kg'
  avgCostPerKg?: Decimal
  optionalRules: ChargeRule[]
  actions: ReactNode
  onOverride: (line: ChargeLineResult) => void
  onToggleRemove: (line: ChargeLineResult) => void
  /** The person may change or remove a calculated charge. */
  canOverride: boolean
  onAdd: (ruleId: string) => void
  onAddOneOff: () => void
}) {
  const { t, i18n } = useTranslation()
  const kg = t('common.kg')
  const qtl = t('common.qtl')
  const lineRow = (line: ChargeLineResult) => (
    <ChargeRow key={line.rule.id} line={line} name={pickName({ name_en: line.rule.nameEn, name_hi: line.rule.nameHi }, i18n.language)}
      basis={chargeBasisText(line, t)} canOverride={canOverride} onOverride={() => onOverride(line)} onToggleRemove={() => onToggleRemove(line)} />
  )
  const q = preview.quantityKg

  return (
    <Panel id={id} className="scroll-mt-20 xl:sticky xl:top-20">
      <PanelHeader title={t('newSale.sections.calculation')} description={t('newSale.calc.preview')} />

      {!preview.grossAmount || !q ? (
        <p className="flex items-start gap-2 px-5 py-6 text-sm text-ink-secondary">
          <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{t('newSale.calc.waiting')}
        </p>
      ) : (
        <dl className="divide-y divide-line">
          <Group>
            <Row strong label={t('newSale.calc.gross')} value={formatRupees(preview.grossAmount.value)}
              note={rate ? (rateUnit === 'per_quintal'
                ? `${formatQtl(q, qtl)} × ${formatRate(rate)}${t('common.perQtl')}`
                : `${formatKg(q, kg)} × ${formatRate(rate)}${t('common.perKg')}`) : undefined} />
          </Group>

          <Group title={t('newSale.charges.invoice')}>
            {preview.invoiceLines.map(lineRow)}
            <Row label={t('newSale.calc.invoiceDeductions')} value={`− ${formatRupees(preview.invoiceDeductionsTotal)}`} strong />
            <DropdownMenu>
              <DropdownMenuTrigger className="mt-1 inline-flex items-center gap-1.5 text-sm font-medium text-primary hover:underline">
                <Plus className="size-4" aria-hidden="true" />{t('newPurchase.charges.addOptional')}
              </DropdownMenuTrigger>
              <DropdownMenuContent align="start">
                {optionalRules.map((r) => (
                  <DropdownMenuItem key={r.id} onSelect={() => onAdd(r.id)}>{pickName({ name_en: r.nameEn, name_hi: r.nameHi }, i18n.language)}</DropdownMenuItem>
                ))}
                <DropdownMenuItem onSelect={onAddOneOff}>{t('oneOff.add')}</DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </Group>

          <div className="bg-primary-subtle px-5 py-4">
            <div className="flex items-baseline justify-between gap-3">
              <dt className="font-semibold text-primary">{t('newSale.calc.receivable')}</dt>
              <dd className="tabular text-kpi font-semibold text-primary">{formatRupees(preview.netReceivable!)}</dd>
            </div>
          </div>

          <Group>
            <Row label={t('newSale.calc.cogs')} value={preview.costOfGoods ? `− ${formatRupees(preview.costOfGoods)}` : '–'}
              note={avgCostPerKg ? t('newSale.calc.cogsNote', { qty: formatKg(q, kg), cost: formatRupees(avgCostPerKg) }) : undefined} />
          </Group>

          {preview.firmLines.length > 0 && (
            <Group title={t('newSale.charges.firm')} note={t('newSale.charges.firmNote')}>
              {preview.firmLines.map(lineRow)}
              <Row label={t('newSale.calc.firmCharges')} value={`− ${formatRupees(preview.firmChargesTotal)}`} />
            </Group>
          )}

          {preview.otherLines.length > 0 && (
            <Group title={t('newSale.charges.other')} note={t('newSale.charges.otherNote')}>
              {preview.otherLines.map(lineRow)}
            </Group>
          )}

          <Group>
            <div className="flex items-baseline justify-between gap-3">
              <dt className="font-semibold text-ink">{t('newSale.calc.margin')}</dt>
              <dd className={cn('tabular text-xl font-semibold', preview.margin?.isNegative() ? 'text-danger' : 'text-ink')}>
                {preview.margin ? formatRupees(preview.margin) : '–'}
              </dd>
            </div>
            {preview.stockAfterKg && (
              <Row label={t('newSale.stock.after')} value={formatKg(preview.stockAfterKg, kg)}
                note={preview.insufficientStock ? undefined : formatQtl(preview.stockAfterKg, qtl)} />
            )}
          </Group>
        </dl>
      )}

      <div className="flex flex-wrap justify-end gap-2 border-t border-line px-5 py-4 max-sm:[&>button]:flex-1">{actions}</div>
    </Panel>
  )
}
