import Decimal from 'decimal.js'

/**
 * Display formatting (PRD 4.7, Tech Stack 7).
 * Money and weights arrive from the API as strings ("123750.00") and are
 * handled as Decimal - never as JavaScript numbers.
 */

/** Indian digit grouping with 2 decimals: "123750" -> "₹1,23,750.00" (same in English and Hindi). */
export function formatRupees(value: string | Decimal): string {
  const d = new Decimal(value).toDecimalPlaces(2, Decimal.ROUND_HALF_UP)
  const negative = d.isNegative()
  const [whole, fraction] = d.abs().toFixed(2).split('.')
  return `${negative ? '-' : ''}₹${groupIndian(whole)}.${fraction}`
}

/** A rate: whole rupees without paise ("2500" -> "₹2,500"), otherwise 2 decimals ("2512.5" -> "₹2,512.50"). */
export function formatRate(value: string | Decimal): string {
  const d = new Decimal(value)
  return d.isInteger() ? `${d.isNegative() ? '-' : ''}₹${groupIndian(d.abs().toFixed(0))}` : formatRupees(d)
}

/** Weight in kg with 3 decimals and Indian grouping: "2500" -> "2,500.000 kg". Pass the unit label in the screen language. */
export function formatKg(value: string | Decimal, unit = 'kg'): string {
  return `${formatNumber(value, 3)} ${unit}`
}

/** Kilograms shown as quintals (1 qtl = 100 kg), 2 decimals: "4950" -> "49.50 qtl". */
export function formatQtl(kg: string | Decimal, unit = 'qtl'): string {
  return `${formatNumber(new Decimal(kg).div(100), 2)} ${unit}`
}

/** Indian grouping with a fixed number of decimals: (123456.5, 2) -> "1,23,456.50". */
export function formatNumber(value: string | Decimal, decimals: number): string {
  const d = new Decimal(value)
  const [whole, fraction] = d.abs().toFixed(decimals, Decimal.ROUND_HALF_UP).split('.')
  return `${d.isNegative() ? '-' : ''}${groupIndian(whole)}${fraction ? '.' + fraction : ''}`
}

/** Business date "2026-11-20" (ISO from the API) -> "20-11-2026". */
export function formatDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-')
  return `${day}-${month}-${year}`
}

/** An instant from the API -> "29-11-2026 15:22", in India time (where the business is). */
export function formatDateTime(iso: string): string {
  const at = new Date(iso)
  const time = at.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Kolkata' })
  return `${formatDate(at.toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' }))} ${time}`
}

/** 1234567 -> 12,34,567 : last 3 digits, then groups of 2. */
function groupIndian(digits: string): string {
  if (digits.length <= 3) return digits
  const last3 = digits.slice(-3)
  const rest = digits.slice(0, -3).replace(/\B(?=(\d{2})+(?!\d))/g, ',')
  return `${rest},${last3}`
}
