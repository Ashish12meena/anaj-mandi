import { describe, expect, it } from 'vitest'
import { bagWeightValue } from './crops'

describe('bagWeightValue', () => {
  it('treats an empty field as no default', () => {
    expect(bagWeightValue('')).toBeNull()
    expect(bagWeightValue('   ')).toBeNull()
  })
  it('drops trailing zeros the server sends back', () => {
    expect(bagWeightValue('50.000')).toBe('50')
    expect(bagWeightValue(' 37.50 ')).toBe('37.5')
  })
  it('passes anything else on for the server to refuse', () => {
    expect(bagWeightValue('fifty')).toBe('fifty')
  })
})
