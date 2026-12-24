import Decimal from 'decimal.js'
import { describe, expect, it } from 'vitest'
import { previewPurchase, type ChargeLineResult, type PurchaseInput, type PurchaseSettings, type RoundedValue } from './purchaseCalculation'

/**
 * Runs every case in calc-test-cases/purchase (repo root) through this engine. The backend runs
 * the same files through PurchaseCalculator.java (SharedPurchaseCasesTest), so the live preview
 * and the server agree to the paisa (Tech Stack 6.1). Only the keys a case gives are checked;
 * decimals are compared as numbers.
 */
const caseFiles = import.meta.glob<string>('../../../../../calc-test-cases/purchase/*.json', { eager: true, query: '?raw', import: 'default' })

type Rounded = { value: string; unrounded?: string } | null
type Line = {
  id?: string; base?: string | null; calculated?: Rounded; removed?: boolean; overridden?: boolean
  final?: string; includesPartBag?: boolean
}
type Case = {
  name: string
  settings: PurchaseSettings
  input: PurchaseInput
  expected: {
    missing?: string[]
    bagWeight?: { value: string; source: string } | null
    bagCount?: string | null
    extraWeight?: string | null
    partBagCounted?: boolean
    chargeBagCount?: string | null
    grossWeight?: Rounded
    weightDeduction?: Rounded
    netWeight?: Rounded
    amountWeight?: string | null
    grossAmount?: Rounded
    farmerLines?: Line[]
    firmLines?: Line[]
    farmerDeductionsTotal?: string
    firmChargesTotal?: string
    netPayable?: Rounded
  }
}

const files = Object.keys(caseFiles).sort()

function decimal(actual: Decimal | null | undefined, expected: string | null, what: string) {
  if (expected === null) {
    expect(actual ?? null, what).toBeNull()
    return
  }
  expect(actual, what).not.toBeNull()
  expect(actual!.equals(new Decimal(expected)), `${what}: ${actual!.toString()} <> ${expected}`).toBe(true)
}

function rounded(actual: RoundedValue | null, expected: Rounded, what: string) {
  if (expected === null) {
    expect(actual, what).toBeNull()
    return
  }
  expect(actual, what).not.toBeNull()
  decimal(actual!.value, expected.value, `${what}.value`)
  if (expected.unrounded !== undefined) decimal(actual!.unrounded, expected.unrounded, `${what}.unrounded`)
}

function lines(actual: ChargeLineResult[], expected: Line[], what: string) {
  expect(actual.map((l) => l.rule.id), `${what} ids`).toEqual(
    expected.map((l, i) => l.id ?? actual[i]?.rule.id))
  expected.forEach((e, i) => {
    const a = actual[i]
    const at = `${what}[${a.rule.id}]`
    if (e.base !== undefined) decimal(a.base, e.base, `${at}.base`)
    if (e.calculated !== undefined) rounded(a.calculated, e.calculated, `${at}.calculated`)
    if (e.removed !== undefined) expect(a.removed, `${at}.removed`).toBe(e.removed)
    if (e.overridden !== undefined) expect(a.overridden, `${at}.overridden`).toBe(e.overridden)
    if (e.final !== undefined) decimal(a.final, e.final, `${at}.final`)
    if (e.includesPartBag !== undefined) expect(Boolean(a.includesPartBag), `${at}.includesPartBag`).toBe(e.includesPartBag)
  })
}

describe('shared calculation cases (calc-test-cases/purchase)', () => {
  it('finds the case files', () => {
    expect(files.length).toBeGreaterThan(0)
  })

  for (const file of files) {
    const cases = JSON.parse(caseFiles[file]) as Case[]
    describe(file, () => {
      for (const c of cases) {
        it(c.name, () => {
          const p = previewPurchase(c.input, c.settings)
          const x = c.expected
          if (x.missing !== undefined) expect(p.missing).toEqual(x.missing)
          if (x.bagWeight !== undefined) {
            if (x.bagWeight === null) expect(p.bagWeight).toBeNull()
            else {
              decimal(p.bagWeight?.value, x.bagWeight.value, 'bagWeight.value')
              expect(p.bagWeight?.source).toBe(x.bagWeight.source)
            }
          }
          if (x.bagCount !== undefined) decimal(p.bagCount, x.bagCount, 'bagCount')
          if (x.extraWeight !== undefined) decimal(p.extraWeight, x.extraWeight, 'extraWeight')
          if (x.partBagCounted !== undefined) expect(p.partBagCounted).toBe(x.partBagCounted)
          if (x.chargeBagCount !== undefined) decimal(p.chargeBagCount, x.chargeBagCount, 'chargeBagCount')
          if (x.grossWeight !== undefined) rounded(p.grossWeight, x.grossWeight, 'grossWeight')
          if (x.weightDeduction !== undefined) rounded(p.weightDeduction, x.weightDeduction, 'weightDeduction')
          if (x.netWeight !== undefined) rounded(p.netWeight, x.netWeight, 'netWeight')
          if (x.amountWeight !== undefined) decimal(p.amountWeight, x.amountWeight, 'amountWeight')
          if (x.grossAmount !== undefined) rounded(p.grossAmount, x.grossAmount, 'grossAmount')
          if (x.farmerLines !== undefined) lines(p.farmerLines, x.farmerLines, 'farmerLines')
          if (x.firmLines !== undefined) lines(p.firmLines, x.firmLines, 'firmLines')
          if (x.farmerDeductionsTotal !== undefined) decimal(p.farmerDeductionsTotal, x.farmerDeductionsTotal, 'farmerDeductionsTotal')
          if (x.firmChargesTotal !== undefined) decimal(p.firmChargesTotal, x.firmChargesTotal, 'firmChargesTotal')
          if (x.netPayable !== undefined) rounded(p.netPayable, x.netPayable, 'netPayable')
        })
      }
    })
  }
})
