import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { crops as demoCrops, godowns as demoGodownSeed } from '@/mocks/data'
import { stockBalances } from '@/mocks/stock'

/**
 * The active firm's godowns (PRD 11.1), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/godowns. Everyone in the firm sees the names (the entry screens need them);
 *   changing them needs settings.godowns, and the stock in them needs a stock permission.
 * - Demo: the sample godowns, kept in this browser tab, with the same rules and error codes as the
 *   backend (GODOWN_NAME_TAKEN, GODOWN_IS_DEFAULT, GODOWN_HAS_STOCK, GODOWN_INACTIVE).
 *
 * Every change refreshes the godown list and the firm settings (which show the default godown).
 */

export type GodownStock = { cropId: string; name_en: string; name_hi: string | null; kg: string; bags: number; value: string }
export type Godown = {
  id: string
  name: string
  address: string
  isDefault: boolean
  isActive: boolean
  /** Empty when the person may not see stock. */
  stock: GodownStock[]
  /** Rupees, decimal string; null when the person may not see stock. */
  stockValue: string | null
}
export type GodownList = { godowns: Godown[] }
export type GodownInput = { name: string; address: string }

const key = (firmId: string | undefined) => ['godowns', firmId] as const

/** Active first (the default first), then deactivated ones. */
export function useGodowns(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.list(firmId!), enabled: firmId !== undefined })
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: key(firmId) }),
    queryClient.invalidateQueries({ queryKey: ['firm-settings', firmId] }),
  ])
  return value
}

export const godownsApi = {
  create: (firmId: string, input: GodownInput) => changed(firmId, source.create(firmId, input)),
  update: (firmId: string, id: string, input: GodownInput) => changed(firmId, source.update(firmId, id, input)),
  setDefault: (firmId: string, id: string) => changed(firmId, source.setDefault(firmId, id)),
  deactivate: (firmId: string, id: string) => changed(firmId, source.deactivate(firmId, id)),
  reactivate: (firmId: string, id: string) => changed(firmId, source.reactivate(firmId, id)),
}

type Source = {
  list(firmId: string): Promise<GodownList>
  create(firmId: string, input: GodownInput): Promise<Godown>
  update(firmId: string, id: string, input: GodownInput): Promise<Godown>
  setDefault(firmId: string, id: string): Promise<Godown>
  deactivate(firmId: string, id: string): Promise<Godown>
  reactivate(firmId: string, id: string): Promise<Godown>
}

// ====================================================================== backend

type GodownWire = {
  id: string; name: string; address: string | null; isDefault: boolean; isActive: boolean; stockValue: string | null
  stock: { cropId: string; cropNameEn: string; cropNameHi: string | null; quantityKg: string; bagCount: number; value: string }[]
}

function fromWire(g: GodownWire): Godown {
  return {
    id: g.id, name: g.name, address: g.address ?? '', isDefault: g.isDefault, isActive: g.isActive, stockValue: g.stockValue,
    stock: g.stock.map((s) => ({ cropId: s.cropId, name_en: s.cropNameEn, name_hi: s.cropNameHi, kg: s.quantityKg, bags: s.bagCount, value: s.value })),
  }
}

const body = (input: GodownInput) => ({ name: input.name.trim(), address: input.address.trim() === '' ? null : input.address.trim() })

const backend: Source = {
  list: async () => {
    const wire = await apiGet<{ godowns: GodownWire[] }>('/api/v1/godowns')
    return { godowns: wire.godowns.map(fromWire) }
  },
  create: async (_f, input) => fromWire(await apiSend<GodownWire>('POST', '/api/v1/godowns', body(input))),
  update: async (_f, id, input) => fromWire(await apiSend<GodownWire>('PUT', `/api/v1/godowns/${id}`, body(input))),
  setDefault: async (_f, id) => fromWire(await apiSend<GodownWire>('PUT', `/api/v1/godowns/${id}/default`)),
  deactivate: async (_f, id) => fromWire(await apiSend<GodownWire>('POST', `/api/v1/godowns/${id}/deactivate`)),
  reactivate: async (_f, id) => fromWire(await apiSend<GodownWire>('POST', `/api/v1/godowns/${id}/reactivate`)),
}

// ====================================================================== demo

type DemoGodown = { id: string; name: string; address: string; isDefault: boolean; isActive: boolean }
const demoStore = new Map<string, DemoGodown[]>()

function demoGodowns(firmId: string): DemoGodown[] {
  let list = demoStore.get(firmId)
  if (!list) {
    list = demoGodownSeed.map((g) => ({ id: g.id, name: g.name_en, address: g.address, isDefault: g.isDefault, isActive: true }))
    demoStore.set(firmId, list)
  }
  return list
}

/** Same order as the backend: active first, the default first, then by name. */
function sorted(list: DemoGodown[]): DemoGodown[] {
  return [...list].sort((a, b) => Number(b.isActive) - Number(a.isActive) || Number(b.isDefault) - Number(a.isDefault)
    || a.name.localeCompare(b.name, 'en', { sensitivity: 'base' }))
}

function withStock(g: DemoGodown): Godown {
  const held = stockBalances.filter((b) => b.godownId === g.id)
  const stock = held.map((b) => {
    const crop = demoCrops.find((c) => c.id === b.cropId)
    return { cropId: b.cropId, name_en: crop?.name_en ?? '', name_hi: crop?.name_hi ?? null, kg: b.kg.toFixed(3), bags: b.bags, value: b.value.toFixed(2) }
  })
  const total = held.reduce((sum, b) => sum.plus(b.value), new Decimal(0))
  return { ...g, stock, stockValue: total.toFixed(2) }
}

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)

function demoFind(firmId: string, id: string): DemoGodown {
  const g = demoGodowns(firmId).find((x) => x.id === id)
  if (!g) throw refuse(404, 'GODOWN_NOT_FOUND', 'Godown not found.')
  return g
}

function demoName(firmId: string, input: GodownInput, exceptId: string | null): string {
  const name = input.name.trim().replace(/\s+/g, ' ')
  if (name === '') {
    throw new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', [{ field: 'name', code: 'REQUIRED', message: 'Enter the godown name.' }], null)
  }
  if (demoGodowns(firmId).some((g) => g.id !== exceptId && g.name.toLowerCase() === name.toLowerCase())) {
    throw refuse(409, 'GODOWN_NAME_TAKEN', 'This firm already has a godown with this name.')
  }
  return name
}

/** The demo firm settings read and set the default godown here, so both screens agree. */
export function demoActiveGodowns(firmId: string): { id: string; name: string; isDefault: boolean }[] {
  return sorted(demoGodowns(firmId)).filter((g) => g.isActive).map(({ id, name, isDefault }) => ({ id, name, isDefault }))
}

export function demoSetDefaultGodown(firmId: string, id: string): void {
  const target = demoFind(firmId, id)
  if (!target.isActive) throw refuse(409, 'GODOWN_INACTIVE', 'This godown is deactivated. Reactivate it first.')
  demoGodowns(firmId).forEach((g) => { g.isDefault = g.id === id })
}

const demo: Source = {
  list: async (firmId) => ({ godowns: sorted(demoGodowns(firmId)).map(withStock) }),
  create: async (firmId, input) => {
    const g: DemoGodown = { id: `g${Date.now()}`, name: demoName(firmId, input, null), address: input.address.trim(), isDefault: false, isActive: true }
    demoGodowns(firmId).push(g)
    return withStock(g)
  },
  update: async (firmId, id, input) => {
    const g = demoFind(firmId, id)
    g.name = demoName(firmId, input, id)
    g.address = input.address.trim()
    return withStock(g)
  },
  setDefault: async (firmId, id) => {
    demoSetDefaultGodown(firmId, id)
    return withStock(demoFind(firmId, id))
  },
  deactivate: async (firmId, id) => {
    const g = demoFind(firmId, id)
    if (g.isDefault) throw refuse(409, 'GODOWN_IS_DEFAULT', 'This is the default godown. Make another godown the default first.')
    if (stockBalances.some((b) => b.godownId === id)) throw refuse(409, 'GODOWN_HAS_STOCK', 'This godown still holds stock. Move or sell it first.')
    g.isActive = false
    return withStock(g)
  },
  reactivate: async (firmId, id) => {
    const g = demoFind(firmId, id)
    g.isActive = true
    return withStock(g)
  },
}

const source: Source = USE_BACKEND ? backend : demo
