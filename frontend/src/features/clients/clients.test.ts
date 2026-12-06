import { describe, expect, it } from 'vitest'
import { ApiError } from '@/services/api/client'
import { emptyParty, sameMobile } from '@/features/parties/parties'
import { clientsApi } from './clients'

// Tests run in demo mode: the same rules and error codes as /api/v1/clients.
const code = (p: Promise<unknown>) => p.then(() => 'OK', (e: unknown) => (e instanceof ApiError ? e.code : String(e)))

describe('clients (demo)', () => {
  it('adds a client with tidied details, found by the number check across farmers and clients', async () => {
    const added = await clientsApi.create('f', { ...emptyParty, name: ' Shree  Ram Mill ', village: 'Khanna', mobile: '98140 11223' })
    expect(added).toMatchObject({ name: 'Shree Ram Mill', village: 'Khanna', mobile: '9814011223', isActive: true })
    const same = await sameMobile('9814011223')
    expect(same.map((p) => `${p.type}:${p.name}`)).toEqual(['farmer:Gurpreet Singh', 'farmer:Kuldeep Kumar', 'client:Shree Ram Mill'])
    expect(await code(clientsApi.create('f', { ...emptyParty, name: 'X', email: 'nope' }))).toBe('VALIDATION_FAILED')
  })

  it('keeps clients and farmers apart', async () => {
    // p1 is a sample farmer, not a client.
    expect(await code(clientsApi.update('f', 'p1', { ...emptyParty, name: 'X' }))).toBe('PARTY_NOT_FOUND')
  })

  it('will not deactivate a client with a balance; a settled one goes and comes back', async () => {
    // k1 Shree Ganesh Flour Mill owes the firm in the sample books.
    expect(await code(clientsApi.deactivate('f', 'k1'))).toBe('PARTY_HAS_BALANCE')
    const added = await clientsApi.create('f', { ...emptyParty, name: 'Settled Mill' })
    expect((await clientsApi.deactivate('f', added.id)).isActive).toBe(false)
    expect((await clientsApi.reactivate('f', added.id)).isActive).toBe(true)
  })
})
