import { describe, expect, it } from 'vitest'
import { ApiError } from '@/services/api/client'
import { emptyFarmer, farmersApi } from './farmers'

// Tests run in demo mode: the same rules and error codes as /api/v1/farmers.
const code = (p: Promise<unknown>) => p.then(() => 'OK', (e: unknown) => (e instanceof ApiError ? e.code : String(e)))
const fields = (p: Promise<unknown>) => p.then(() => [], (e: unknown) => (e instanceof ApiError ? e.errors.map((f) => f.field) : []))

describe('farmers (demo)', () => {
  it('adds a farmer with tidied details; a shared number is only a warning', async () => {
    // Gurpreet Singh (p1) and Kuldeep Kumar (p7), sample farmers, already share 98140 11223.
    const added = await farmersApi.create('f', { ...emptyFarmer, name: '  Mohan   Lal ', village: ' Ikolaha ', mobile: '+91 98140-11223' })
    expect(added).toMatchObject({ name: 'Mohan Lal', village: 'Ikolaha', mobile: '9814011223', isActive: true })
    expect(added.balance?.isZero()).toBe(true)

    const same = await farmersApi.sameMobile('f', '098140 11223')
    expect(same.map((p) => p.name)).toEqual(['Gurpreet Singh', 'Kuldeep Kumar', 'Mohan Lal'])
    expect((await farmersApi.sameMobile('f', '9814011223', added.id)).map((p) => p.name)).toEqual(['Gurpreet Singh', 'Kuldeep Kumar'])
    expect(await farmersApi.sameMobile('f', '12345')).toEqual([])
  })

  it('refuses a missing name, a bad mobile and a bad email, field by field', async () => {
    expect(await fields(farmersApi.create('f', { ...emptyFarmer, name: ' ', mobile: '12345', email: 'x@' }))).toEqual(['name', 'mobile', 'email'])
    expect(await code(farmersApi.create('f', { ...emptyFarmer, name: 'X', mobile: '12345' }))).toBe('VALIDATION_FAILED')
  })

  it('edits details and clears the mobile', async () => {
    const added = await farmersApi.create('f', { ...emptyFarmer, name: 'Ram', mobile: '9876500001' })
    const edited = await farmersApi.update('f', added.id, { ...emptyFarmer, name: 'Ram Singh', district: 'Ludhiana' })
    expect(edited).toMatchObject({ name: 'Ram Singh', mobile: '', district: 'Ludhiana' })
    expect(await code(farmersApi.update('f', 'nobody', { ...emptyFarmer, name: 'X' }))).toBe('PARTY_NOT_FOUND')
  })

  it('will not deactivate a farmer with a balance; a settled one goes and comes back', async () => {
    const owed = (await farmersApi.sameMobile('f', '9814011223')).find((p) => p.name === 'Gurpreet Singh')!
    expect(await code(farmersApi.deactivate('f', owed.id))).toBe('PARTY_HAS_BALANCE')
    const added = await farmersApi.create('f', { ...emptyFarmer, name: 'Settled Farmer' })
    expect((await farmersApi.deactivate('f', added.id)).isActive).toBe(false)
    expect((await farmersApi.reactivate('f', added.id)).isActive).toBe(true)
  })
})
