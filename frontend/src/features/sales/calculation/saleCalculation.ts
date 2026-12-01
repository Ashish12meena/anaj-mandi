import Decimal from 'decimal.js'
import { roundTo, type ChargeLineInput, type ChargeLineResult, type ChargeRule, type RoundedValue } from '@/features/purchases/calculation/purchaseCalculation'

/**
 * Sale calculation preview - PRD 14.4, with exact decimals. The server recalculates on
 * confirmation and is the authority (guideline 7.4).
 *
 *   1. Gross sale amount  = quantity in the rate unit x rate
 *   2. Net receivable     = gross - lines deducted from the client bill
 *   3. Cost of goods sold = quantity x current average cost per kg (godown + crop)
 *   4. Sale margin        = net receivable - cost of goods - firm-paid lines
 *
 * Money is rounded to Rs 0.01 half up (PRD 5.6 default; no sale rounding rules are defined).
 */
export type SaleSettings = { charges: ChargeRule[] }

export type SaleInput = {
  quantityKg?: string
  rate?: string
  rateUnit: 'per_quintal' | 'per_kg'
  bagCount?: string
  vehicleCount?: string
  /** Stock of the chosen godown + crop when the sale is entered. */
  stock: { availableKg: Decimal; avgCostPerKg: Decimal } | null
  addedRuleIds?: string[]
  lines?: ChargeLineInput[]
}

export type SalePreview = {
  missing: string[]
  insufficientStock: boolean
  quantityKg: Decimal | null
  grossAmount: RoundedValue | null
  invoiceLines: ChargeLineResult[]
  firmLines: ChargeLineResult[]
  otherLines: ChargeLineResult[]
  invoiceDeductionsTotal: Decimal
  firmChargesTotal: Decimal
  netReceivable: Decimal | null
  costOfGoods: Decimal | null
  margin: Decimal | null
  stockAfterKg: Decimal | null
}

const MONEY = { precision: '0.01', mode: 'half_up' } as const
const money = (v: Decimal): RoundedValue => { const r = roundTo(v, MONEY); return { unrounded: v, value: r, rounded: !r.equals(v) } }

function num(text?: string): Decimal | null {
  if (!text || text.trim() === '') return null
  try { const d = new Decimal(text.trim()); return d.isFinite() && d.gt(0) ? d : null } catch { return null }
}

export function previewSale(input: SaleInput, settings: SaleSettings): SalePreview {
  const missing: string[] = []
  const qty = num(input.quantityKg)
  const rate = num(input.rate)
  const bags = num(input.bagCount)
  const vehicles = num(input.vehicleCount) ?? new Decimal(1)
  if (!qty) missing.push('quantity')
  if (!rate) missing.push('rate')
  if (!input.stock) missing.push('stock')

  const empty = (): SalePreview => ({ missing, insufficientStock: false, quantityKg: qty, grossAmount: null, invoiceLines: [], firmLines: [],
    otherLines: [], invoiceDeductionsTotal: new Decimal(0), firmChargesTotal: new Decimal(0), netReceivable: null, costOfGoods: null,
    margin: null, stockAfterKg: qty && input.stock ? input.stock.availableKg.minus(qty) : null })
  if (!qty || !rate) return empty()

  // 1. Gross sale amount
  const grossAmount = money(input.rateUnit === 'per_quintal' ? qty.div(100).times(rate) : qty.times(rate))

  // Charge lines (same bases as purchase lines, PRD 5.4)
  const applied = settings.charges.filter((c) => c.autoApply || input.addedRuleIds?.includes(c.id))
  const lines: ChargeLineResult[] = applied.map((rule) => {
    const r = new Decimal(rule.rate)
    let base: Decimal | null = null
    let amount = new Decimal(0)
    switch (rule.basis) {
      case 'per_quintal': base = qty.div(100); amount = base.times(r); break
      case 'per_kg': base = qty; amount = base.times(r); break
      case 'per_bag': base = bags ?? new Decimal(0); amount = base.times(r); break
      case 'per_vehicle': base = vehicles; amount = base.times(r); break
      case 'percent': base = grossAmount.value; amount = base.times(r).div(100); break
      case 'fixed': base = null; amount = r; break
    }
    const calculated = money(amount)
    const state = input.lines?.find((l) => l.ruleId === rule.id)
    const override = num(state?.overrideAmount)
    const removed = Boolean(state?.removed)
    return { rule, base, calculated, removed, overridden: !removed && override !== null, overrideReason: state?.overrideReason,
      final: removed ? new Decimal(0) : override ?? calculated.value }
  })
  const invoiceLines = lines.filter((l) => l.rule.treatment === 'deduct_from_invoice')
  const firmLines = lines.filter((l) => l.rule.treatment === 'firm_pays')
  const otherLines = lines.filter((l) => l.rule.treatment === 'other_party')
  const sum = (ls: ChargeLineResult[]) => ls.reduce((s, l) => s.plus(l.final), new Decimal(0))
  const invoiceDeductionsTotal = sum(invoiceLines)
  const firmChargesTotal = sum(firmLines)

  // 2. Net receivable; 3. cost of goods sold; 4. margin. "Other party" lines have no money effect.
  const netReceivable = grossAmount.value.minus(invoiceDeductionsTotal)
  const costOfGoods = input.stock ? roundTo(qty.times(input.stock.avgCostPerKg), MONEY) : null
  const margin = costOfGoods ? netReceivable.minus(costOfGoods).minus(firmChargesTotal) : null
  const insufficientStock = Boolean(input.stock && qty.gt(input.stock.availableKg))

  return { missing, insufficientStock, quantityKg: qty, grossAmount, invoiceLines, firmLines, otherLines, invoiceDeductionsTotal,
    firmChargesTotal, netReceivable, costOfGoods, margin, stockAfterKg: input.stock ? input.stock.availableKg.minus(qty) : null }
}
