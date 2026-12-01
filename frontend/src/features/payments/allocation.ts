import Decimal from 'decimal.js'

/**
 * Applying a farmer payment or client receipt to open bills - PRD 12.3 (same rules for both):
 * - by default the oldest unpaid bill is settled first;
 * - the user may change the amounts;
 * - a bill is never paid beyond its outstanding amount;
 * - the payment is never applied for more than its own amount;
 * - whatever is not applied stays as an advance.
 *
 * Preview only: the server re-applies the same rules when the entry is saved.
 */
export type OpenBill = { id: string; date: string; outstanding: Decimal }

const ZERO = new Decimal(0)
const AMOUNT = /^\d+(\.\d{1,2})?$/

export const isAmount = (value: string) => AMOUNT.test(value.trim()) && new Decimal(value.trim()).gt(0)

/**
 * Oldest bill first (by date, then the order given). Returns the amount per bill id as text.
 * `firstBillId`: the bill the farmer brought to the counter ("Pay this bill") is settled first, then the rest
 * oldest first (the user can still change every line, PRD 12.3).
 */
export function allocateOldestFirst(amount: string, bills: OpenBill[], firstBillId?: string): Record<string, string> {
  let left = isAmount(amount) ? new Decimal(amount.trim()) : ZERO
  const result: Record<string, string> = {}
  const ordered = bills.map((b, i) => ({ b, i })).sort((x, y) =>
    Number(y.b.id === firstBillId) - Number(x.b.id === firstBillId) || x.b.date.localeCompare(y.b.date) || x.i - y.i)
  for (const { b } of ordered) {
    const applied = Decimal.min(left, b.outstanding)
    result[b.id] = applied.gt(0) ? applied.toFixed(2) : ''
    left = left.minus(applied)
  }
  return result
}

export type AllocationSummary = {
  amount: Decimal | null
  applied: Decimal
  /** The part not applied to a bill: becomes an advance (PRD 12.2). */
  advance: Decimal
  /** Bill id -> problem with that line. */
  lineErrors: Record<string, 'invalid' | 'over_outstanding'>
  overApplied: boolean
}

export function summarizeAllocation(amount: string, bills: OpenBill[], allocation: Record<string, string>): AllocationSummary {
  const total = isAmount(amount) ? new Decimal(amount.trim()) : null
  const lineErrors: AllocationSummary['lineErrors'] = {}
  let applied = ZERO
  for (const b of bills) {
    const raw = (allocation[b.id] ?? '').trim()
    if (!raw) continue
    if (!AMOUNT.test(raw)) { lineErrors[b.id] = 'invalid'; continue }
    const v = new Decimal(raw)
    if (v.gt(b.outstanding)) lineErrors[b.id] = 'over_outstanding'
    applied = applied.plus(v)
  }
  const overApplied = total !== null && applied.gt(total)
  return { amount: total, applied, advance: total && !overApplied ? total.minus(applied) : ZERO, lineErrors, overApplied }
}
