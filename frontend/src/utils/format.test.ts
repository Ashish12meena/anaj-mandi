import { describe, expect, it } from 'vitest'
import { formatDate, formatKg, formatQtl, formatRate, formatRupees } from './format'

describe('formatRupees', () => {
  it('uses Indian digit grouping (PRD 4.7)', () => {
    expect(formatRupees('123750')).toBe('₹1,23,750.00')
    expect(formatRupees('121864.00')).toBe('₹1,21,864.00')
    expect(formatRupees('10000000.5')).toBe('₹1,00,00,000.50')
  })
  it('handles small and negative amounts', () => {
    expect(formatRupees('250')).toBe('₹250.00')
    expect(formatRupees('-1500')).toBe('-₹1,500.00')
  })
  it('rounds half up to the paisa using exact decimals', () => {
    expect(formatRupees('59749.995')).toBe('₹59,750.00')
    expect(formatRupees('0.105')).toBe('₹0.11')
  })
})

describe('formatKg', () => {
  it('shows 3 decimals with Indian grouping', () => {
    expect(formatKg('2500')).toBe('2,500.000 kg')
    expect(formatKg('125000.5')).toBe('1,25,000.500 kg')
  })
})

describe('formatDate', () => {
  it('shows DD-MM-YYYY', () => {
    expect(formatDate('2026-11-20')).toBe('20-11-2026')
  })
})

describe('formatRate and formatQtl', () => {
  it('drops paise only when the rate is whole', () => {
    expect(formatRate('2500')).toBe('₹2,500')
    expect(formatRate('2512.5')).toBe('₹2,512.50')
  })
  it('shows kilograms as quintals (1 qtl = 100 kg)', () => {
    expect(formatQtl('4950')).toBe('49.50 qtl')
  })
})
