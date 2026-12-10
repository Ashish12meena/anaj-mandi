import { describe, expect, it } from 'vitest'
import { adminMandisApi, standardWire } from './adminMandis'

describe('standard settings wire bodies', () => {
  it('sends enums in upper case and the expense category only when the firm pays', () => {
    const charge = {
      appliesTo: 'purchase' as const, cropId: null, nameEn: ' Mandi fee ', nameHi: ' ', basis: 'percent' as const, rate: ' 1.25 ',
      treatment: 'deduct_from_farmer' as const, expenseCategoryKey: 'mandi_fee', autoApply: true,
    }
    expect(standardWire.charge(charge)).toEqual({
      appliesTo: 'PURCHASE', cropId: null, nameEn: 'Mandi fee', nameHi: null, basis: 'PERCENT', rate: '1.25',
      treatment: 'DEDUCT_FROM_FARMER', expenseCategoryKey: null, autoApply: true,
    })
    expect(standardWire.charge({ ...charge, treatment: 'firm_pays' }).expenseCategoryKey).toBe('MANDI_FEE')
  })

  it('sends the part-bag weight only from a set weight', () => {
    expect(standardWire.options({ amountWeightBasis: 'gross_weight', partBag: { mode: 'from_kg', minKg: '10' } }))
      .toEqual({ amountWeightBasis: 'GROSS_WEIGHT', partBagMode: 'FROM_KG', partBagMinKg: '10' })
    expect(standardWire.options({ amountWeightBasis: 'net_weight', partBag: { mode: 'never', minKg: '10' } }))
      .toEqual({ amountWeightBasis: 'NET_WEIGHT', partBagMode: 'NEVER', partBagMinKg: null })
    expect(standardWire.rounding({ target: 'net_weight', precision: '1', mode: 'half_down' }))
      .toEqual({ target: 'NET_WEIGHT', precision: '1', mode: 'HALF_DOWN' })
    expect(standardWire.bag({ cropId: 'c1', kg: ' 50 ' })).toEqual({ cropId: 'c1', bagWeightKg: '50' })
  })
})

describe('demo standard settings', () => {
  it('marks edits as unpublished, refuses a second rule for one target, and publishes once', async () => {
    await expect(adminMandisApi.publish('m2', 'k1')).rejects.toMatchObject({ code: 'NOTHING_TO_PUBLISH' })

    const added = await adminMandisApi.saveRoundingRule('m2', null, { target: 'net_weight', precision: '1.0', mode: 'half_down' }, 'k2')
    expect(added.hasUnpublishedChanges).toBe(true)
    expect(added.roundingRules).toEqual([expect.objectContaining({ target: 'net_weight', precision: '1', mode: 'half_down' })])
    await expect(adminMandisApi.saveRoundingRule('m2', null, { target: 'net_weight', precision: '1', mode: 'up' }, 'k3'))
      .rejects.toMatchObject({ code: 'STANDARD_RULE_TAKEN' })

    const published = await adminMandisApi.publish('m2', 'k4')
    expect(published.publishedVersion).toBe(2)
    expect(published.hasUnpublishedChanges).toBe(false)

    const removed = await adminMandisApi.removeRule('m2', 'rounding', added.roundingRules[0].id)
    expect(removed.roundingRules).toEqual([])
    expect(removed.hasUnpublishedChanges).toBe(true)
  })

  it('needs an expense category for a charge the firm pays', async () => {
    await expect(adminMandisApi.saveCharge('m2', null, {
      appliesTo: 'sale', cropId: null, nameEn: 'Freight', nameHi: '', basis: 'per_quintal', rate: '40',
      treatment: 'firm_pays', expenseCategoryKey: null, autoApply: true,
    }, 'k5')).rejects.toMatchObject({ code: 'VALIDATION_FAILED' })
  })
})
