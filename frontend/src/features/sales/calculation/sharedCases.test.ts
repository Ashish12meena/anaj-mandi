import Decimal from 'decimal.js'
import { describe, expect, it } from 'vitest'
import type { ChargeLineResult, RoundedValue } from '@/features/purchases/calculation/purchaseCalculation'
import { previewSale, type SaleInput, type SaleSettings } from './saleCalculation'

/**
 * Runs every case in calc-test-cases/sale (repo root) through this engine. The backend runs the
 * same files through SaleCalculator.java (SharedSaleCasesTest), so the sale screen and the
 * confirmed sale agree to the paisa. Only the keys a case gives are checked; decimals are compared
 * as numbers.
 */
const caseFiles = import.meta.glob<string>('../../../../../calc-test-cases/sale/*.json', { eager: true, query: '?raw', import: 'default' })

type Rounded = { value: string; unrounded?: string } | null
type Line = { id?: string; base?: string | null; calculated?: Rounded; removed?: boolean; overridden?: boolean; final?: string }
type Case = {
  name: string
  settings: SaleSettings
  input: SaleInput
  expected: {
    missing?: string[]
    insufficientStock?: boolean
    grossAmount?: Rounded
    invoiceLines?: Line[]
    firmLines?: Line[]
    otherLines?: Line[]
    invoiceDeductionsTotal?: string
    firmChargesTotal?: string
    netReceivable?: string | null
    costOfGoods?: string | null
    margin?: string | null
    stockAfterKg?: string | null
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
  expect(actual.map((l) => l.rule.id), `${what} ids`).toEqual(expected.map((l, i) => l.id ?? actual[i]?.rule.id))
  expected.forEach((e, i) => {
    const a = actual[i]
    const at = `${what}[${a.rule.id}]`
    if (e.base !== undefined) decimal(a.base, e.base, `${at}.base`)
    if (e.calculated !== undefined) rounded(a.calculated, e.calculated, `${at}.calculated`)
    if (e.removed !== undefined) expect(a.removed, `${at}.removed`).toBe(e.removed)
    if (e.overridden !== undefined) expect(a.overridden, `${at}.overridden`).toBe(e.overridden)
    if (e.final !== undefined) decimal(a.final, e.final, `${at}.final`)
  })
}

describe('shared calculation cases (calc-test-cases/sale)', () => {
  it('finds the case files', () => {
    expect(files.length).toBeGreaterThan(0)
  })

  for (const file of files) {
    const cases = JSON.parse(caseFiles[file]) as Case[]
    describe(file, () => {
      for (const c of cases) {
        it(c.name, () => {
          const s = previewSale(c.input, c.settings)
          const x = c.expected
          if (x.missing !== undefined) expect(s.missing).toEqual(x.missing)
          if (x.insufficientStock !== undefined) expect(s.insufficientStock).toBe(x.insufficientStock)
          if (x.grossAmount !== undefined) rounded(s.grossAmount, x.grossAmount, 'grossAmount')
          if (x.invoiceLines !== undefined) lines(s.invoiceLines, x.invoiceLines, 'invoiceLines')
          if (x.firmLines !== undefined) lines(s.firmLines, x.firmLines, 'firmLines')
          if (x.otherLines !== undefined) lines(s.otherLines, x.otherLines, 'otherLines')
          if (x.invoiceDeductionsTotal !== undefined) decimal(s.invoiceDeductionsTotal, x.invoiceDeductionsTotal, 'invoiceDeductionsTotal')
          if (x.firmChargesTotal !== undefined) decimal(s.firmChargesTotal, x.firmChargesTotal, 'firmChargesTotal')
          if (x.netReceivable !== undefined) decimal(s.netReceivable, x.netReceivable, 'netReceivable')
          if (x.costOfGoods !== undefined) decimal(s.costOfGoods, x.costOfGoods, 'costOfGoods')
          if (x.margin !== undefined) decimal(s.margin, x.margin, 'margin')
          if (x.stockAfterKg !== undefined) decimal(s.stockAfterKg, x.stockAfterKg, 'stockAfterKg')
        })
      }
    })
  }
})
