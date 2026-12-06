import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { isValidMobile, normaliseMobile } from '@/utils/mobile'
import { addFarmer, allFarmers, findFarmer, updateFarmer, type Farmer as DemoFarmer } from '@/mocks/farmerStore'
import { allClients } from '@/mocks/clientStore'

/**
 * The active firm's farmers (PRD 7.1, 7.3, 7.5, 12.1), for both modes (app/config.ts). Owner and
 * staff alike list, add, edit, deactivate and reactivate them.
 *
 * - Backend: /api/v1/farmers, and /api/v1/parties/same-mobile for the duplicate-number warning
 *   (farmers and clients; a warning, never a block). The balance comes from the books, so it is
 *   zero until purchases and payments are connected.
 * - Demo: the sample farmers (`mocks/farmerStore`, shared with the purchase and payment screens),
 *   with their sample balances, the same rules and the same error codes.
 *
 * A farmer with a balance either way cannot be deactivated (PARTY_HAS_BALANCE): deactivating hides
 * them from the purchase and payment pickers, and money owed must not disappear from view.
 */

export type FarmerDetails = {
  name: string
  /** 10 digits, e.g. "9814011223"; '' when not known. */
  mobile: string
  email: string
  village: string
  address: string
  district: string
  state: string
  notes: string
}
export type Farmer = FarmerDetails & {
  id: string
  isActive: boolean
  /** Positive: the firm owes the farmer. Negative: the farmer holds an advance (PRD 12.1). */
  balance: Decimal
  /** "YYYY-MM-DD" of the latest purchase, payment or opening balance; null when none. */
  lastActivity: string | null
}
export type SameMobileParty = { id: string; type: 'farmer' | 'client'; name: string; village: string; isActive: boolean }

export const emptyFarmer: FarmerDetails = { name: '', mobile: '', email: '', village: '', address: '', district: '', state: '', notes: '' }

const key = (firmId: string | undefined) => ['farmers', firmId] as const

/** Every farmer, active or not, by name. */
export function useFarmers(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.list(firmId!), enabled: firmId !== undefined })
}

export function useFarmer(firmId: string | undefined, id: string) {
  return useQuery({ queryKey: [...key(firmId), id], queryFn: () => source.get(firmId!, id), enabled: firmId !== undefined, retry: false })
}

/** Who else uses this number (farmers and clients). Asked only once the number is a valid mobile. */
export function useSameMobile(firmId: string | undefined, mobile: string, exceptId?: string) {
  const digits = normaliseMobile(mobile)
  return useQuery({
    queryKey: ['same-mobile', firmId, digits, exceptId ?? null],
    queryFn: () => farmersApi.sameMobile(firmId!, digits, exceptId),
    enabled: firmId !== undefined && isValidMobile(digits),
    staleTime: 30_000,
  })
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: key(firmId) }),
    queryClient.invalidateQueries({ queryKey: ['same-mobile', firmId] }),
  ])
  return value
}

export const farmersApi = {
  create: (firmId: string, input: FarmerDetails) => changed(firmId, source.create(firmId, input)),
  update: (firmId: string, id: string, input: FarmerDetails) => changed(firmId, source.update(firmId, id, input)),
  deactivate: (firmId: string, id: string) => changed(firmId, source.deactivate(firmId, id)),
  reactivate: (firmId: string, id: string) => changed(firmId, source.reactivate(firmId, id)),
  /** Farmers and clients already using this number, by name; [] when the number is not a valid mobile. */
  sameMobile: (firmId: string, mobile: string, exceptId?: string) => source.sameMobile(firmId, mobile, exceptId),
}

type Source = {
  list(firmId: string): Promise<Farmer[]>
  get(firmId: string, id: string): Promise<Farmer>
  create(firmId: string, input: FarmerDetails): Promise<Farmer>
  update(firmId: string, id: string, input: FarmerDetails): Promise<Farmer>
  deactivate(firmId: string, id: string): Promise<Farmer>
  reactivate(firmId: string, id: string): Promise<Farmer>
  sameMobile(firmId: string, mobile: string, exceptId?: string): Promise<SameMobileParty[]>
}

// ====================================================================== backend

type PartyWire = {
  id: string; name: string; mobile: string | null; email: string | null; villageCity: string | null; address: string | null
  district: string | null; state: string | null; notes: string | null; isActive: boolean; balance: string; lastActivityOn: string | null
}

const fromWire = (p: PartyWire): Farmer => ({
  id: p.id, name: p.name, mobile: p.mobile ? normaliseMobile(p.mobile) : '', email: p.email ?? '', village: p.villageCity ?? '',
  address: p.address ?? '', district: p.district ?? '', state: p.state ?? '', notes: p.notes ?? '',
  isActive: p.isActive, balance: new Decimal(p.balance), lastActivity: p.lastActivityOn,
})

const toWire = (d: FarmerDetails) => ({
  name: d.name, mobile: d.mobile, email: d.email, villageCity: d.village, address: d.address, district: d.district, state: d.state, notes: d.notes,
})

const backend: Source = {
  list: async () => (await apiGet<{ parties: PartyWire[] }>('/api/v1/farmers')).parties.map(fromWire),
  get: async (_f, id) => fromWire(await apiGet<PartyWire>(`/api/v1/farmers/${encodeURIComponent(id)}`)),
  create: async (_f, d) => fromWire(await apiSend<PartyWire>('POST', '/api/v1/farmers', toWire(d))),
  update: async (_f, id, d) => fromWire(await apiSend<PartyWire>('PUT', `/api/v1/farmers/${encodeURIComponent(id)}`, toWire(d))),
  deactivate: async (_f, id) => fromWire(await apiSend<PartyWire>('POST', `/api/v1/farmers/${encodeURIComponent(id)}/deactivate`)),
  reactivate: async (_f, id) => fromWire(await apiSend<PartyWire>('POST', `/api/v1/farmers/${encodeURIComponent(id)}/reactivate`)),
  sameMobile: async (_f, mobile, exceptId) => {
    const query = new URLSearchParams({ mobile, ...(exceptId ? { except: exceptId } : {}) })
    const wire = await apiGet<{ parties: { id: string; type: 'FARMER' | 'CLIENT'; name: string; villageCity: string | null; isActive: boolean }[] }>(
      `/api/v1/parties/same-mobile?${query}`)
    return wire.parties.map((p) => ({ id: p.id, type: p.type === 'FARMER' ? 'farmer' : 'client', name: p.name, village: p.villageCity ?? '', isActive: p.isActive }))
  },
}

// ====================================================================== demo

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)

const fromDemo = (f: DemoFarmer): Farmer => ({
  id: f.id, name: f.name, mobile: normaliseMobile(f.mobile), email: f.email ?? '', village: f.village, address: f.address ?? '',
  district: f.district ?? '', state: f.state ?? '', notes: f.notes ?? '', isActive: f.isActive !== false,
  balance: f.balance, lastActivity: f.lastActivity || null,
})

function demoFind(id: string): DemoFarmer {
  const f = findFarmer(id)
  if (!f) throw refuse(404, 'PARTY_NOT_FOUND', 'Not found. It may belong to another firm.')
  return f
}

const tidy = (value: string) => value.trim().replace(/\s+/g, ' ')

/** The backend's checks: name required; mobile and email empty or valid. */
function demoValid(d: FarmerDetails) {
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

const demo: Source = {
  list: async () => [...allFarmers()].sort(byName).map(fromDemo),
  get: async (_f, id) => fromDemo(demoFind(id)),
  create: async (_f, d) => fromDemo(addFarmer(demoValid(d))),
  update: async (_f, id, d) => {
    demoFind(id)
    return fromDemo(updateFarmer(id, demoValid(d))!)
  },
  deactivate: async (_f, id) => {
    const f = demoFind(id)
    if (f.isActive === false) return fromDemo(f)
    if (!f.balance.isZero()) throw refuse(409, 'PARTY_HAS_BALANCE', 'This record still has a balance. Settle it before deactivating.')
    return fromDemo(updateFarmer(id, { isActive: false })!)
  },
  reactivate: async (_f, id) => {
    demoFind(id)
    return fromDemo(updateFarmer(id, { isActive: true })!)
  },
  sameMobile: async (_f, mobile, exceptId) => {
    const digits = normaliseMobile(mobile)
    if (!isValidMobile(digits)) return []
    const same = (p: { id: string; mobile: string }) => p.id !== exceptId && normaliseMobile(p.mobile) === digits
    return [
      ...allFarmers().filter(same).map((f) => ({ id: f.id, type: 'farmer' as const, name: f.name, village: f.village, isActive: f.isActive !== false })),
      ...allClients().filter(same).map((c) => ({ id: c.id, type: 'client' as const, name: c.name, village: c.village, isActive: true })),
    ].sort(byName)
  },
}

const source: Source = USE_BACKEND ? backend : demo
