import { describe, expect, it } from 'vitest'
import { actualWeightInKg } from './actualWeight'

describe('actual weight', () => {
  it('turns quintals into kg exactly and leaves kg as typed', () => {
    expect(actualWeightInKg('20.03', 'quintal')).toBe('2003')
    expect(actualWeightInKg('0.00001', 'quintal')).toBe('0.001')
    expect(actualWeightInKg('2003.5', 'kg')).toBe('2003.5')
    expect(actualWeightInKg('abc', 'quintal')).toBe('abc')
  })
})
