import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { isValidMobile, normaliseMobile } from '@/utils/mobile'
import type { FarmerBase, PartyExtra } from '@/mocks/data'
import { allFarmers } from '@/mocks/farmerStore'
import { allClients } from '@/mocks/clientStore'

/**
 * Farmers and clients of the active firm (PRD 7), for both modes (app/config.ts). The two are the
 * same kind of record; `features/farmers/farmers.ts` and `features/clients/clients.ts` each make
 * one module with {@link partyModule}.
 *
 * - Backend: /api/v1/farmers or /api/v1/clients, and /api/v1/parties/same-mobile for the
 *   duplicate-number warning (both kinds; a warning, never a block, PRD 7.3). The balance comes
 *   from the books, so it is zero until purchases, sales and payments are connected.
 * - Demo: the sample store of that kind (shared with the purchase, sale and payment screens), with
 *   its sample balances, the same rules and the same error codes.
 *
 * A party with a balance either way cannot be deactivated (PARTY_HAS_BALANCE): deactivating hides
 * it from the pickers, and money owed must not disappear from view.
 */

export type PartyKind = 'farmer' | 'client'
export type PartyDetails = {
  name: string
  /** 10 digits, e.g. "9814011223"; '' when not known. */
  mobile: string
  email: string
  /** Village or town / city. */
  village: string
  address: string
  district: string
  state: string
  notes: string
}
export type Party = PartyDetails & {
  id: string
  isActive: boolean
  /**
   * Farmer: positive = the firm owes the farmer, negative = the farmer holds an advance (PRD 12.1).
   * Client: positive = the client owes the firm, negative = an advance from the client (PRD 14.6).
   * Null: this person may choose the party but not see what is owed.
   */
  balance: Decimal | null
  /** "YYYY-MM-DD" of the latest purchase or sale, payment or opening balance; null when none. */
  lastActivity: string | null
}
export type SameMobileParty = { id: string; type: PartyKind; name: string; village: string; isActive: boolean }

export const emptyParty: PartyDetails = { name: '', mobile: '', email: '', village: '', address: '', district: '', state: '', notes: '' }

type DemoParty = FarmerBase & PartyExtra & { balance: Decimal; lastActivity: string; isActive?: boolean }
type DemoEditable = Pick<FarmerBase, 'name' | 'village' | 'mobile'> & PartyExtra
/** The sample store of one kind, from `src/mocks`. */
export type DemoPartyStore = {
  all(): DemoParty[]
  find(id: string): DemoParty | undefined
  add(input: DemoEditable): DemoParty
  update(id: string, patch: Partial<DemoEditable & { isActive: boolean }>): DemoParty | undefined
}

type Source = {
  list(): Promise<Party[]>
  get(id: string): Promise<Party>
  create(input: PartyDetails): Promise<Party>
  update(id: string, input: PartyDetails): Promise<Party>
  deactivate(id: string): Promise<Party>
  reactivate(id: string): Promise<Party>
}

/** Farmers and clients already using this number, by name; [] when the number is not a valid mobile. */
export function sameMobile(mobile: string, exceptId?: string): Promise<SameMobileParty[]> {
  return USE_BACKEND ? backendSameMobile(mobile, exceptId) : demoSameMobile(mobile, exceptId)
}

/** Who else uses this number (farmers and clients). Asked only once the number is a valid mobile. */
export function useSameMobile(firmId: string | undefined, mobile: string, exceptId?: string) {
  const digits = normaliseMobile(mobile)
  return useQuery({
    queryKey: ['same-mobile', firmId, digits, exceptId ?? null],
    queryFn: () => sameMobile(digits, exceptId),
    enabled: firmId !== undefined && isValidMobile(digits),
    staleTime: 30_000,
  })
}

export type PartyApi = {
  create(firmId: string, input: PartyDetails): Promise<Party>
  update(firmId: string, id: string, input: PartyDetails): Promise<Party>
  deactivate(firmId: string, id: string): Promise<Party>
  reactivate(firmId: string, id: string): Promise<Party>
}

/** Hooks and actions for one kind of party. */
export function partyModule(kind: PartyKind, demoStore: DemoPartyStore) {
  const source: Source = USE_BACKEND ? backendSource(kind === 'farmer' ? '/api/v1/farmers' : '/api/v1/clients') : demoSource(demoStore)
  const key = (firmId: string | undefined) => [kind === 'farmer' ? 'farmers' : 'clients', firmId] as const

  async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
    const value = await result
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: key(firmId) }),
      queryClient.invalidateQueries({ queryKey: ['same-mobile', firmId] }),
    ])
    return value
  }

  const api: PartyApi = {
    create: (firmId, input) => changed(firmId, source.create(input)),
    update: (firmId, id, input) => changed(firmId, source.update(id, input)),
    deactivate: (firmId, id) => changed(firmId, source.deactivate(id)),
    reactivate: (firmId, id) => changed(firmId, source.reactivate(id)),
  }

  return {
    /** Every one of this kind, active or not, by name. */
    useList: (firmId: string | undefined) =>
      useQuery({ queryKey: key(firmId), queryFn: () => source.list(), enabled: firmId !== undefined }),
    useOne: (firmId: string | undefined, id: string) =>
      useQuery({ queryKey: [...key(firmId), id], queryFn: () => source.get(id), enabled: firmId !== undefined, retry: false }),
    api,
  }
}

// ====================================================================== backend

type PartyWire = {
  id: string; name: string; mobile: string | null; email: string | null; villageCity: string | null; address: string | null
  district: string | null; state: string | null; notes: string | null; isActive: boolean; balance: string | null; lastActivityOn: string | null
}

const fromWire = (p: PartyWire): Party => ({
  id: p.id, name: p.name, mobile: p.mobile ? normaliseMobile(p.mobile) : '', email: p.email ?? '', village: p.villageCity ?? '',
  address: p.address ?? '', district: p.district ?? '', state: p.state ?? '', notes: p.notes ?? '',
  isActive: p.isActive, balance: p.balance === null ? null : new Decimal(p.balance), lastActivity: p.lastActivityOn,
})

const toWire = (d: PartyDetails) => ({
  name: d.name, mobile: d.mobile, email: d.email, villageCity: d.village, address: d.address, district: d.district, state: d.state, notes: d.notes,
})

function backendSource(base: string): Source {
  const one = (id: string) => `${base}/${encodeURIComponent(id)}`
  return {
    list: async () => (await apiGet<{ parties: PartyWire[] }>(base)).parties.map(fromWire),
    get: async (id) => fromWire(await apiGet<PartyWire>(one(id))),
    create: async (d) => fromWire(await apiSend<PartyWire>('POST', base, toWire(d))),
    update: async (id, d) => fromWire(await apiSend<PartyWire>('PUT', one(id), toWire(d))),
    deactivate: async (id) => fromWire(await apiSend<PartyWire>('POST', `${one(id)}/deactivate`)),
    reactivate: async (id) => fromWire(await apiSend<PartyWire>('POST', `${one(id)}/reactivate`)),
  }
}

async function backendSameMobile(mobile: string, exceptId?: string): Promise<SameMobileParty[]> {
  const query = new URLSearchParams({ mobile, ...(exceptId ? { except: exceptId } : {}) })
  const wire = await apiGet<{ parties: { id: string; type: 'FARMER' | 'CLIENT'; name: string; villageCity: string | null; isActive: boolean }[] }>(
    `/api/v1/parties/same-mobile?${query}`)
  return wire.parties.map((p) => ({ id: p.id, type: p.type === 'FARMER' ? 'farmer' : 'client', name: p.name, village: p.villageCity ?? '', isActive: p.isActive }))
}

// ====================================================================== demo

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)

const fromDemo = (p: DemoParty): Party => ({
  id: p.id, name: p.name, mobile: normaliseMobile(p.mobile), email: p.email ?? '', village: p.village, address: p.address ?? '',
  district: p.district ?? '', state: p.state ?? '', notes: p.notes ?? '', isActive: p.isActive !== false,
  balance: p.balance, lastActivity: p.lastActivity || null,
})

const tidy = (value: string) => value.trim().replace(/\s+/g, ' ')

/** The backend's checks: name required; mobile and email empty or valid. */
function demoValid(d: PartyDetails): DemoEditable {
  const errors: { field: string; code: string; message: string }[] = []
  const name = tidy(d.name)
  if (!name) errors.push({ field: 'name', code: 'REQUIRED', message: 'Enter the name.' })
  if (d.mobile.trim() && !isValidMobile(d.mobile)) errors.push({ field: 'mobile', code: 'INVALID_FORMAT', message: 'Enter a 10-digit Indian mobile number, or leave it empty.' })
  if (d.email.trim() && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(d.email.trim())) errors.push({ field: 'email', code: 'INVALID_FORMAT', message: 'Enter a valid email address, or leave it empty.' })
  if (errors.length) throw new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', errors, null)
  const digits = normaliseMobile(d.mobile)
  return {
    name, village: tidy(d.village), mobile: digits ? `${digits.slice(0, 5)} ${digits.slice(5)}` : '',
    email: d.email.trim(), address: d.address.trim(), district: tidy(d.district), state: tidy(d.state), notes: d.notes.trim(),
  }
}

const byName = (a: { name: string }, b: { name: string }) => a.name.localeCompare(b.name, 'en', { sensitivity: 'base' })

function demoSource(store: DemoPartyStore): Source {
  const find = (id: string): DemoParty => {
    const p = store.find(id)
    if (!p) throw refuse(404, 'PARTY_NOT_FOUND', 'Not found. It may belong to another firm.')
    return p
  }
  return {
    list: async () => [...store.all()].sort(byName).map(fromDemo),
    get: async (id) => fromDemo(find(id)),
    create: async (d) => fromDemo(store.add(demoValid(d))),
    update: async (id, d) => {
      find(id)
      return fromDemo(store.update(id, demoValid(d))!)
    },
    deactivate: async (id) => {
      const p = find(id)
      if (p.isActive === false) return fromDemo(p)
      if (!p.balance.isZero()) throw refuse(409, 'PARTY_HAS_BALANCE', 'This record still has a balance. Settle it before deactivating.')
      return fromDemo(store.update(id, { isActive: false })!)
    },
    reactivate: async (id) => {
      find(id)
      return fromDemo(store.update(id, { isActive: true })!)
    },
  }
}

async function demoSameMobile(mobile: string, exceptId?: string): Promise<SameMobileParty[]> {
  const digits = normaliseMobile(mobile)
  if (!isValidMobile(digits)) return []
  const same = (p: { id: string; mobile: string }) => p.id !== exceptId && normaliseMobile(p.mobile) === digits
  const match = (type: PartyKind) => (p: DemoParty): SameMobileParty => ({ id: p.id, type, name: p.name, village: p.village, isActive: p.isActive !== false })
  return [...allFarmers().filter(same).map(match('farmer')), ...allClients().filter(same).map(match('client'))].sort(byName)
}
