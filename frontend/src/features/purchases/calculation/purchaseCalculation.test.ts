import { describe, expect, it } from 'vitest'
import { previewPurchase, roundTo, type PurchaseSettings } from './purchaseCalculation'

/** PRD 9.6 worked example settings (firm + mandi + wheat). */
const prdExample: PurchaseSettings = {
  bagWeightDefault: { value: '50', source: 'mandi_crop' },
  weightDeductions: [{ basis: 'per_bag_kg', value: '0.5' }],
  amountWeightBasis: 'net_weight',
  charges: [
    { id: 'fee', nameEn: 'Mandi fee', basis: 'percent', rate: '1', treatment: 'deduct_from_farmer', autoApply: true },
    { id: 'bag', nameEn: 'Bag charge', basis: 'per_bag', rate: '5', treatment: 'deduct_from_farmer', autoApply: true },
    { id: 'load', nameEn: 'Loading', basis: 'per_quintal', rate: '3', treatment: 'deduct_from_farmer', autoApply: true },
  ],
  rounding: {},
}

describe('purchase preview - PRD 9.6 worked example', () => {
  const p = previewPurchase({ weightMode: 'bags', bagCount: '100', rate: '2500', rateUnit: 'per_quintal' }, prdExample)

  it('follows every step of the table', () => {
    expect(p.missing).toEqual([])
    expect(p.bagWeight?.value.toFixed(3)).toBe('50.000')
    expect(p.bagWeight?.source).toBe('mandi_crop')
    expect(p.grossWeight?.value.toFixed(3)).toBe('5000.000')
    expect(p.weightDeduction?.value.toFixed(3)).toBe('50.000')
    expect(p.netWeight?.value.toFixed(3)).toBe('4950.000')
    expect(p.grossAmount?.value.toFixed(2)).toBe('123750.00')
    expect(p.farmerLines.map((l) => l.final.toFixed(2))).toEqual(['1237.50', '500.00', '148.50'])
    expect(p.farmerDeductionsTotal.toFixed(2)).toBe('1886.00')
    expect(p.netPayable?.value.toFixed(2)).toBe('121864.00')
  })

  it('an override replaces the calculated amount; a removed line counts zero', () => {
    const q = previewPurchase({
      weightMode: 'bags', bagCount: '100', rate: '2500', rateUnit: 'per_quintal',
      lines: [{ ruleId: 'load', removed: true }, { ruleId: 'bag', overrideAmount: '400', overrideReason: 'Own bags' }],
    }, prdExample)
    expect(q.farmerDeductionsTotal.toFixed(2)).toBe('1637.50')      // 1237.50 + 400 + 0
    expect(q.netPayable?.value.toFixed(2)).toBe('122112.50')
  })

  it('firm-paid lines do not reduce the farmer amount (PRD 9.7)', () => {
    const withFirmPaid: PurchaseSettings = {
      ...prdExample,
      charges: [...prdExample.charges,
        { id: 'weigh', nameEn: 'Weighment', basis: 'fixed', rate: '50', treatment: 'firm_pays', autoApply: true }],
    }
    const q = previewPurchase({ weightMode: 'bags', bagCount: '100', rate: '2500', rateUnit: 'per_quintal' }, withFirmPaid)
    expect(q.firmChargesTotal.toFixed(2)).toBe('50.00')
    expect(q.netPayable?.value.toFixed(2)).toBe('121864.00')
  })
})

describe('rounding - PRD 9.6 illustration: net weight to 1 kg, half down', () => {
  const rule = { precision: '1', mode: 'half_down' } as const
  it('4,950.50 kg -> 4,950 kg and 4,950.51 kg -> 4,951 kg', async () => {
    const { default: Decimal } = await import('decimal.js')
    expect(roundTo(new Decimal('4950.50'), rule).toString()).toBe('4950')
    expect(roundTo(new Decimal('4950.51'), rule).toString()).toBe('4951')
  })

  it('keeps both the unrounded and the rounded value', () => {
    const p = previewPurchase(
      { weightMode: 'actual', actualWeightKg: '4950.50', rate: '2500', rateUnit: 'per_quintal' },
      { ...prdExample, weightDeductions: [], charges: [], rounding: { net_weight: rule } },
    )
    expect(p.netWeight?.unrounded.toFixed(2)).toBe('4950.50')
    expect(p.netWeight?.value.toFixed(0)).toBe('4950')
    expect(p.netWeight?.rounded).toBe(true)
  })
})

describe('extra weight of a part-filled bag', () => {
  it('is added to bags x bag weight; per-bag lines still use the full-bag count', () => {
    // 20 bags x 50 kg + 30 kg = 1,030 kg; bag deduction 20 x 0.5 = 10 kg; net 1,020 kg
    const p = previewPurchase({ weightMode: 'bags', bagCount: '20', extraWeightKg: '30', rate: '2500', rateUnit: 'per_quintal' }, prdExample)
    expect(p.extraWeight?.toFixed(3)).toBe('30.000')
    expect(p.grossWeight?.value.toFixed(3)).toBe('1030.000')
    expect(p.weightDeduction?.value.toFixed(3)).toBe('10.000')
    expect(p.netWeight?.value.toFixed(3)).toBe('1020.000')
    expect(p.grossAmount?.value.toFixed(2)).toBe('25500.00')
    expect(p.farmerLines.find((l) => l.rule.id === 'bag')?.final.toFixed(2)).toBe('100.00')
  })

  it('is ignored in actual-weight mode and when blank or zero', () => {
    const actual = previewPurchase({ weightMode: 'actual', actualWeightKg: '1000', bagCount: '20', extraWeightKg: '30', rate: '2500', rateUnit: 'per_quintal' }, prdExample)
    expect(actual.grossWeight?.value.toFixed(3)).toBe('1000.000')
    expect(actual.extraWeight).toBeNull()
    const zero = previewPurchase({ weightMode: 'bags', bagCount: '20', extraWeightKg: '0', rate: '2500', rateUnit: 'per_quintal' }, prdExample)
    expect(zero.grossWeight?.value.toFixed(3)).toBe('1000.000')
    expect(zero.extraWeight).toBeNull()
  })
})

describe('missing inputs', () => {
  it('reports what is needed instead of guessing', () => {
    const p = previewPurchase({ weightMode: 'bags', rateUnit: 'per_quintal' }, { ...prdExample, bagWeightDefault: null })
    expect(p.missing).toEqual(['bagCount', 'bagWeight', 'rate'])
    expect(p.netPayable).toBeNull()
  })
})

describe('part-filled bag rule (mandi setting, owner review 1 Dec 2026)', () => {
  const buy = (extraWeightKg: string, partBag?: PurchaseSettings['partBag']) =>
    previewPurchase({ weightMode: 'bags', bagCount: '100', extraWeightKg, rate: '2500', rateUnit: 'per_quintal' }, { ...prdExample, partBag })
  const bagCharge = (p: ReturnType<typeof buy>) => p.farmerLines.find((l) => l.rule.id === 'bag')!

  it('never: the extra weight is added to the weight but per-bag charges stay on full bags', () => {
    const p = buy('30', { mode: 'never' })
    expect(p.grossWeight?.value.toFixed(3)).toBe('5030.000')
    expect(p.partBagCounted).toBe(false)
    expect(bagCharge(p).final.toFixed(2)).toBe('500.00')
  })

  it('missing rule behaves like never', () => {
    expect(bagCharge(buy('30')).final.toFixed(2)).toBe('500.00')
  })

  it('any weight: even 0.005 kg counts as one more bag for per-bag charges', () => {
    const p = buy('0.005', { mode: 'any_weight' })
    expect(p.partBagCounted).toBe(true)
    expect(p.chargeBagCount?.toString()).toBe('101')
    expect(bagCharge(p).final.toFixed(2)).toBe('505.00')
    expect(bagCharge(p).includesPartBag).toBe(true)
  })

  it('from 10 kg: 9.999 kg does not count, exactly 10 kg does', () => {
    expect(bagCharge(buy('9.999', { mode: 'from_kg', minKg: '10' })).final.toFixed(2)).toBe('500.00')
    expect(bagCharge(buy('10', { mode: 'from_kg', minKg: '10' })).final.toFixed(2)).toBe('505.00')
    expect(bagCharge(buy('30', { mode: 'from_kg', minKg: '10' })).final.toFixed(2)).toBe('505.00')
  })

  it('the per-bag weight deduction always uses full bags only', () => {
    const p = buy('30', { mode: 'any_weight' })
    expect(p.weightDeduction?.value.toFixed(3)).toBe('50.000')     // 100 x 0.5 kg, not 101
  })

  it('no extra weight: nothing changes', () => {
    const p = buy('', { mode: 'any_weight' })
    expect(p.partBagCounted).toBe(false)
    expect(bagCharge(p).final.toFixed(2)).toBe('500.00')
  })
})
