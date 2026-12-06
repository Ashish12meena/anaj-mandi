/** Indian mobile numbers, as typed and as shown (PRD 4.1: the mobile number is the sign-in ID). */

/** Keeps the last 10 digits of "+91 98765 43210", "098765 43210", etc. */
export function normaliseMobile(value: string): string {
  const digits = value.replace(/\D/g, '')
  return digits.length > 10 ? digits.slice(-10) : digits
}

export function isValidMobile(value: string): boolean {
  return /^[6-9]\d{9}$/.test(normaliseMobile(value))
}

/** "9876543210" → "+91 98765 43210" */
export function displayMobile(value: string): string {
  const m = normaliseMobile(value)
  return m.length === 10 ? `+91 ${m.slice(0, 5)} ${m.slice(5)}` : value
}

/** "9876543210" → "98765 43210": the compact form for tables and forms ('' stays ''). */
export function shortMobile(value: string): string {
  const m = normaliseMobile(value)
  return m.length === 10 ? `${m.slice(0, 5)} ${m.slice(5)}` : value
}
