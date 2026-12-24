import Decimal from 'decimal.js'

/** How the actual weight is typed. It is always calculated and saved in kg. */
export type WeightUnit = 'kg' | 'quintal'

const NUMBER = /^\d+(\.\d+)?$/

/** The typed weight in kg; text that is not a number is returned as it is, for the form to refuse. */
export function actualWeightInKg(typed: string, unit: WeightUnit): string {
  const v = typed.trim()
  return unit === 'quintal' && NUMBER.test(v) ? new Decimal(v).times(100).toFixed() : typed
}
