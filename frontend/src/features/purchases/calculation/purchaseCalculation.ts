import Decimal from 'decimal.js'

/**
 * Purchase calculation preview - PRD 9.4, step by step, with exact decimals.
 *
 * This is a PREVIEW (design guideline 7.4): the server recalculates on confirmation and is
 * the authority. Its twin is backend `domain/calculation/PurchaseCalculator.java`; both pass
 * every case in `calc-test-cases/purchase` (sharedCases.test.ts here), so a purchase gives the
 * same figures on the screen and on the server.
 *
 * Rate per bag is not supported yet: PRD 9.4 step 6 ("weight converted to the rate unit")
 * does not say how weight converts to bags. Open question, see docs/conventions.md.
 */

export type RoundingTarget =
  | 'bag_weight' | 'gross_weight' | 'weight_deduction' | 'net_weight'
  | 'charge_amount' | 'gross_amount' | 'net_payable'
export type RoundingMethod = 'half_up' | 'half_down' | 'up' | 'down'
export type RoundingRule = { precision: string; mode: RoundingMethod }

export type ChargeBasis = 'per_quintal' | 'per_kg' | 'per_bag' | 'per_vehicle' | 'percent' | 'fixed'
/** Purchase: deduct_from_farmer | firm_pays. Sale: deduct_from_invoice | firm_pays | other_party (PRD 5.4, 14.3). */
export type ChargeTreatment = 'deduct_from_farmer' | 'firm_pays' | 'deduct_from_invoice' | 'other_party'

export type ChargeRule = {
  id: string
  nameEn: string
  nameHi?: string
  basis: ChargeBasis
  rate: string
  treatment: ChargeTreatment
  autoApply: boolean
  expenseCategory?: string
  /** A line typed for this purchase only (PRD 9.5); not from the settings. */
  oneOff?: boolean
}

export type WeightDeductionRule = { basis: 'per_bag_kg' | 'per_quintal_kg' | 'percent_of_gross'; value: string }

/**
 * Mandi setting (owner review 1 Dec 2026): does the loose weight of a part-filled bag (Bags mode "extra weight")
 * count as one more bag for PER-BAG CHARGES? Mandis differ:
 * - never: it never counts;
 * - any_weight: it counts at any weight, even a few grams;
 * - from_kg: it counts only when the extra weight is at least `minKg` (e.g. 10 kg).
 * The per-bag weight deduction always uses full bags only.
 */
export type PartBagRule = { mode: 'never' | 'any_weight' | 'from_kg'; minKg?: string }

export type PurchaseSettings = {
  /** Mandi + crop default, else firm crop default (PRD 5.7); null = must be entered. */
  bagWeightDefault: { value: string; source: 'mandi_crop' | 'crop' } | null
  weightDeductions: WeightDeductionRule[]
  amountWeightBasis: 'net_weight' | 'gross_weight'
  charges: ChargeRule[]
  rounding: Partial<Record<RoundingTarget, RoundingRule>>
  /** Part-filled bag rule of the firm's mandi; missing = never counts. */
  partBag?: PartBagRule
}

export type ChargeLineInput = { ruleId: string; removed?: boolean; overrideAmount?: string; overrideReason?: string }

export type PurchaseInput = {
  weightMode: 'bags' | 'actual'
  /** Full bags. Empty with an actual weight: worked out from the bag weight. */
  bagCount?: string
  /** Typed on this purchase; overrides the default (PRD 5.7 step 1). */
  bagWeightKg?: string
  /** Bags mode only: loose weight of a part-filled bag, added to bags x bag weight. Counts as a bag for per-bag
   *  charges only as the mandi's part-bag rule says (PartBagRule). */
  extraWeightKg?: string
  actualWeightKg?: string
  rate?: string
  rateUnit: 'per_quintal' | 'per_kg'
  vehicleCount?: string
  /** Optional (non-automatic) rules the user added. */
  addedRuleIds?: string[]
  lines?: ChargeLineInput[]
}

export type RoundedValue = { unrounded: Decimal; value: Decimal; rounded: boolean }

export type ChargeLineResult = {
  rule: ChargeRule
  base: Decimal | null
  calculated: RoundedValue
  removed: boolean
  overridden: boolean
  overrideReason?: string
  final: Decimal
  /** Per-bag line whose bag count includes the part-filled bag. */
  includesPartBag?: boolean
}

export type PurchasePreview = {
  missing: string[]
  bagWeight: { value: Decimal; source: 'transaction' | 'mandi_crop' | 'crop' | 'manual' } | null
  /** Full bags: as typed, or worked out from the actual weight; null when unknown. */
  bagCount: Decimal | null
  /** Extra (part-bag) weight included in the gross weight; null when none. */
  extraWeight: Decimal | null
  /** True when the part-filled bag counts as one more bag for per-bag charges (mandi rule). */
  partBagCounted: boolean
  /** Bags used for per-bag charges: full bags (+1 when the part bag counts). */
  chargeBagCount: Decimal | null
  grossWeight: RoundedValue | null
  weightDeduction: RoundedValue | null
  netWeight: RoundedValue | null
  amountWeight: Decimal | null
  grossAmount: RoundedValue | null
  farmerLines: ChargeLineResult[]
  firmLines: ChargeLineResult[]
  farmerDeductionsTotal: Decimal
  firmChargesTotal: Decimal
  netPayable: RoundedValue | null
}

const DEFAULT_WEIGHT: RoundingRule = { precision: '0.001', mode: 'half_up' }   // PRD 5.6: weights keep 3 dp
const DEFAULT_MONEY: RoundingRule = { precision: '0.01', mode: 'half_up' }     // PRD 5.6: money to Rs 0.01
const WEIGHT_TARGETS: RoundingTarget[] = ['bag_weight', 'gross_weight', 'weight_deduction', 'net_weight']

const MODE: Record<RoundingMethod, Decimal.Rounding> = {
  half_up: Decimal.ROUND_HALF_UP,
  half_down: Decimal.ROUND_HALF_DOWN,
  up: Decimal.ROUND_CEIL,
  down: Decimal.ROUND_FLOOR,
}

/** Round to a precision such as 1, 0.5 or 0.01: round(value / precision) x precision (Tech Stack 6.2). */
export function roundTo(value: Decimal, rule: RoundingRule): Decimal {
  const p = new Decimal(rule.precision)
  return value.div(p).toDecimalPlaces(0, MODE[rule.mode]).times(p)
}

function round(value: Decimal, target: RoundingTarget, settings: PurchaseSettings): RoundedValue {
  const rule = settings.rounding[target] ?? (WEIGHT_TARGETS.includes(target) ? DEFAULT_WEIGHT : DEFAULT_MONEY)
  const rounded = roundTo(value, rule)
  return { unrounded: value, value: rounded, rounded: !rounded.equals(value) }
}

function num(text: string | undefined): Decimal | null {
  if (text === undefined || text.trim() === '') return null
  try {
    const d = new Decimal(text.trim())
    return d.isFinite() && d.gte(0) ? d : null
  } catch {
    return null
  }
}

export function previewPurchase(input: PurchaseInput, settings: PurchaseSettings): PurchasePreview {
  const missing: string[] = []
  let bags = num(input.bagCount)
  const vehicles = num(input.vehicleCount) ?? new Decimal(1)
  const rate = num(input.rate)

  // 1. Bag weight: transaction -> mandi + crop -> firm crop -> manual (PRD 5.7)
  let bagWeight: PurchasePreview['bagWeight'] = null
  const typed = num(input.bagWeightKg)
  if (typed) bagWeight = { value: round(typed, 'bag_weight', settings).value, source: settings.bagWeightDefault ? 'transaction' : 'manual' }
  else if (settings.bagWeightDefault) {
    bagWeight = { value: round(new Decimal(settings.bagWeightDefault.value), 'bag_weight', settings).value, source: settings.bagWeightDefault.source }
  }

  // 2. Gross weight (bags mode: bags x bag weight + extra weight of a part-filled bag)
  let grossWeight: RoundedValue | null = null
  const extra = input.weightMode === 'bags' ? num(input.extraWeightKg) : null
  let extraWeight = extra && extra.gt(0) ? extra : null
  if (input.weightMode === 'actual') {
    const actual = num(input.actualWeightKg)
    if (actual) grossWeight = round(actual, 'gross_weight', settings)
    else missing.push('actualWeight')
    // No bags typed: full bags at the bag weight, and what is left over is a part-filled bag.
    if (!bags && actual && bagWeight && bagWeight.value.gt(0)) {
      bags = actual.divToInt(bagWeight.value)
      const left = actual.minus(bags.times(bagWeight.value))
      extraWeight = left.gt(0) ? left : null
    }
  } else {
    if (!bags) missing.push('bagCount')
    if (!bagWeight) missing.push('bagWeight')
    if (bags && bagWeight) grossWeight = round(bags.times(bagWeight.value).plus(extraWeight ?? 0), 'gross_weight', settings)
  }
  // Only charges that apply to this purchase count: an optional per-bag charge not added needs no bags (PRD 9.3).
  const applied = settings.charges.filter((c) => c.autoApply || input.addedRuleIds?.includes(c.id))
  const needsBags = settings.weightDeductions.some((r) => r.basis === 'per_bag_kg')
    || applied.some((c) => c.basis === 'per_bag')
  if (input.weightMode === 'actual' && needsBags && !bags) missing.push('bagCountForRules')

  // Part-filled bag: one more bag for per-bag charges when the mandi rule says so.
  const partBag = settings.partBag ?? { mode: 'never' }
  const partBagCounted = Boolean(extraWeight) && (partBag.mode === 'any_weight'
    || (partBag.mode === 'from_kg' && extraWeight!.gte(num(partBag.minKg) ?? 0)))
  const chargeBagCount = bags ? bags.plus(partBagCounted ? 1 : 0) : null

  if (!rate) missing.push('rate')
  if (!grossWeight) {
    return { missing, bagWeight, bagCount: bags, extraWeight, partBagCounted, chargeBagCount, grossWeight: null, weightDeduction: null, netWeight: null, amountWeight: null,
      grossAmount: null, farmerLines: [], firmLines: [], farmerDeductionsTotal: new Decimal(0),
      firmChargesTotal: new Decimal(0), netPayable: null }
  }

  // 3. Weight deduction
  let deduction = new Decimal(0)
  for (const r of settings.weightDeductions) {
    const v = new Decimal(r.value)
    if (r.basis === 'per_bag_kg') deduction = deduction.plus(bags ? bags.times(v) : 0)
    if (r.basis === 'per_quintal_kg') deduction = deduction.plus(grossWeight.value.div(100).times(v))
    if (r.basis === 'percent_of_gross') deduction = deduction.plus(grossWeight.value.times(v).div(100))
  }
  const weightDeduction = round(deduction, 'weight_deduction', settings)

  // 4. Net weight; 5. weight used for the amount
  const netWeight = round(grossWeight.value.minus(weightDeduction.value), 'net_weight', settings)
  const amountWeight = settings.amountWeightBasis === 'net_weight' ? netWeight.value : grossWeight.value

  // 6. Gross purchase amount
  const grossAmount = rate
    ? round(input.rateUnit === 'per_quintal' ? amountWeight.div(100).times(rate) : amountWeight.times(rate), 'gross_amount', settings)
    : null

  // 7. Charge lines
  const lines: ChargeLineResult[] = applied.map((rule) => {
    const r = new Decimal(rule.rate)
    let base: Decimal | null = null
    let amount = new Decimal(0)
    switch (rule.basis) {
      case 'per_quintal': base = amountWeight.div(100); amount = base.times(r); break
      case 'per_kg': base = amountWeight; amount = base.times(r); break
      case 'per_bag': base = chargeBagCount ?? new Decimal(0); amount = base.times(r); break
      case 'per_vehicle': base = vehicles; amount = base.times(r); break
      case 'percent': base = grossAmount?.value ?? new Decimal(0); amount = base.times(r).div(100); break
      case 'fixed': base = null; amount = r; break
    }
    const calculated = round(amount, 'charge_amount', settings)
    const state = input.lines?.find((l) => l.ruleId === rule.id)
    const override = num(state?.overrideAmount)
    const removed = Boolean(state?.removed)
    const final = removed ? new Decimal(0) : override ?? calculated.value
    return { rule, base, calculated, removed, overridden: !removed && override !== null, overrideReason: state?.overrideReason, final,
      includesPartBag: rule.basis === 'per_bag' && partBagCounted }
  })
  const farmerLines = lines.filter((l) => l.rule.treatment === 'deduct_from_farmer')
  const firmLines = lines.filter((l) => l.rule.treatment === 'firm_pays')
  const farmerDeductionsTotal = farmerLines.reduce((s, l) => s.plus(l.final), new Decimal(0))
  const firmChargesTotal = firmLines.reduce((s, l) => s.plus(l.final), new Decimal(0))

  // 8. Net farmer payable (firm-paid lines do not reduce it, PRD 9.7)
  const netPayable = grossAmount ? round(grossAmount.value.minus(farmerDeductionsTotal), 'net_payable', settings) : null

  return { missing, bagWeight, bagCount: bags, extraWeight, partBagCounted, chargeBagCount, grossWeight, weightDeduction, netWeight, amountWeight, grossAmount,
    farmerLines, firmLines, farmerDeductionsTotal, firmChargesTotal, netPayable }
}
