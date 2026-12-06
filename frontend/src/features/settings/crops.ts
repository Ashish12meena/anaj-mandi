import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { currentUser } from '@/mocks/data'
import { cropSettings } from '@/mocks/settings'
import { stockBalances } from '@/mocks/stock'

/**
 * Crops as the active firm uses them (PRD 6, 5.7), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/crops. Active system crops plus the firm's own crops, each with the firm's
 *   default bag weight. Only an owner changes them (OWNER_ONLY). System crops: names fixed and
 *   always active (CROP_IS_SYSTEM), but the firm sets its own bag weight.
 * - Demo: the sample crops in this browser tab, with the same rules and error codes.
 */

export type Crop = {
  id: string
  name_en: string
  name_hi: string | null
  isSystem: boolean
  isActive: boolean
  /** Decimal string in kg, e.g. "37.5"; null when the firm has no default. */
  bagWeightKg: string | null
}
export type CropList = { myRole: Role; crops: Crop[] }
export type CropInput = { nameEn: string; nameHi: string; bagWeightKg: string }

const key = (firmId: string | undefined) => ['crops', firmId] as const

/** Active first, then by English name. */
export function useCrops(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.list(firmId!), enabled: firmId !== undefined })
}

/** "" → null; "50.000" → "50"; otherwise as typed (the server validates). */
export function bagWeightValue(typed: string): string | null {
  const v = typed.trim()
  if (v === '') return null
  return /^\d+(\.\d+)?$/.test(v) ? new Decimal(v).toString() : v
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await queryClient.invalidateQueries({ queryKey: key(firmId) })
  return value
}

export const cropsApi = {
  create: (firmId: string, input: CropInput) => changed(firmId, source.create(firmId, input)),
  /** Firm crops only: names. */
  rename: (firmId: string, id: string, input: Pick<CropInput, 'nameEn' | 'nameHi'>) => changed(firmId, source.rename(firmId, id, input)),
  /** Any crop; "" clears the firm default. */
  setBagWeight: (firmId: string, id: string, bagWeightKg: string) => changed(firmId, source.setBagWeight(firmId, id, bagWeightKg)),
  deactivate: (firmId: string, id: string) => changed(firmId, source.deactivate(firmId, id)),
  reactivate: (firmId: string, id: string) => changed(firmId, source.reactivate(firmId, id)),
}

type Source = {
  list(firmId: string): Promise<CropList>
  create(firmId: string, input: CropInput): Promise<Crop>
  rename(firmId: string, id: string, input: Pick<CropInput, 'nameEn' | 'nameHi'>): Promise<Crop>
  setBagWeight(firmId: string, id: string, bagWeightKg: string): Promise<Crop>
  deactivate(firmId: string, id: string): Promise<Crop>
  reactivate(firmId: string, id: string): Promise<Crop>
}

// ====================================================================== backend

type CropWire = { id: string; nameEn: string; nameHi: string | null; isSystem: boolean; isActive: boolean; bagWeightKg: string | null }

const fromWire = (c: CropWire): Crop => ({
  id: c.id, name_en: c.nameEn, name_hi: c.nameHi, isSystem: c.isSystem, isActive: c.isActive,
  bagWeightKg: c.bagWeightKg === null ? null : new Decimal(c.bagWeightKg).toString(),
})
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

const backend: Source = {
  list: async () => {
    const wire = await apiGet<{ myRole: 'OWNER' | 'STAFF'; crops: CropWire[] }>('/api/v1/crops')
    return { myRole: wire.myRole === 'OWNER' ? 'owner' : 'staff', crops: wire.crops.map(fromWire) }
  },
  create: async (_f, i) => fromWire(await apiSend<CropWire>('POST', '/api/v1/crops', {
    nameEn: i.nameEn.trim(), nameHi: orNull(i.nameHi), bagWeightKg: bagWeightValue(i.bagWeightKg),
  })),
  rename: async (_f, id, i) => fromWire(await apiSend<CropWire>('PUT', `/api/v1/crops/${id}`, { nameEn: i.nameEn.trim(), nameHi: orNull(i.nameHi) })),
  setBagWeight: async (_f, id, kg) => fromWire(await apiSend<CropWire>('PUT', `/api/v1/crops/${id}/bag-weight`, { bagWeightKg: bagWeightValue(kg) })),
  deactivate: async (_f, id) => fromWire(await apiSend<CropWire>('POST', `/api/v1/crops/${id}/deactivate`)),
  reactivate: async (_f, id) => fromWire(await apiSend<CropWire>('POST', `/api/v1/crops/${id}/reactivate`)),
}

// ====================================================================== demo

const demoStore = new Map<string, Crop[]>()

function demoCrops(firmId: string): Crop[] {
  let list = demoStore.get(firmId)
  if (!list) {
    list = cropSettings
      .filter((c) => !c.system || c.active)          // inactive system crops are not offered to firms
      .map((c) => ({ id: c.id, name_en: c.name_en, name_hi: c.name_hi || null, isSystem: c.system, isActive: c.active, bagWeightKg: c.bagKg || null }))
    demoStore.set(firmId, list)
  }
  return list
}

const sorted = (list: Crop[]) => [...list].sort((a, b) => Number(b.isActive) - Number(a.isActive)
  || a.name_en.localeCompare(b.name_en, 'en', { sensitivity: 'base' }))
const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const invalid = (field: string, message: string) => new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', [{ field, code: 'INVALID_FORMAT', message }], null)

function demoFind(firmId: string, id: string): Crop {
  const c = demoCrops(firmId).find((x) => x.id === id)
  if (!c) throw refuse(404, 'CROP_NOT_FOUND', 'Crop not found.')
  return c
}

function demoOwn(firmId: string, id: string): Crop {
  const c = demoFind(firmId, id)
  if (c.isSystem) throw refuse(409, 'CROP_IS_SYSTEM', 'System crops are managed by the platform. You can set your bag weight for them.')
  return c
}

function demoName(firmId: string, nameEn: string, exceptId: string | null): string {
  const name = nameEn.trim().replace(/\s+/g, ' ')
  if (name === '') throw invalid('nameEn', 'Enter the crop name.')
  if (demoCrops(firmId).some((c) => c.id !== exceptId && c.name_en.toLowerCase() === name.toLowerCase())) {
    throw refuse(409, 'CROP_NAME_TAKEN', 'A crop with this name already exists.')
  }
  return name
}

function demoBagWeight(typed: string): string | null {
  const v = bagWeightValue(typed)
  if (v === null) return null
  if (!/^\d+(\.\d{1,3})?$/.test(v) || new Decimal(v).lte(0) || new Decimal(v).gt(1000)) {
    throw invalid('bagWeightKg', 'Bag weight is more than 0 and at most 1000 kg, with up to 3 decimals.')
  }
  return v
}

const demo: Source = {
  list: async (firmId) => ({ myRole: currentUser.role, crops: sorted(demoCrops(firmId)) }),
  create: async (firmId, i) => {
    const crop: Crop = {
      id: `c${Date.now()}`, name_en: demoName(firmId, i.nameEn, null), name_hi: i.nameHi.trim() || null,
      isSystem: false, isActive: true, bagWeightKg: demoBagWeight(i.bagWeightKg),
    }
    demoCrops(firmId).push(crop)
    return crop
  },
  rename: async (firmId, id, i) => {
    const c = demoOwn(firmId, id)
    c.name_en = demoName(firmId, i.nameEn, id)
    c.name_hi = i.nameHi.trim() || null
    return c
  },
  setBagWeight: async (firmId, id, kg) => {
    const c = demoFind(firmId, id)
    c.bagWeightKg = demoBagWeight(kg)
    return c
  },
  deactivate: async (firmId, id) => {
    const c = demoOwn(firmId, id)
    if (stockBalances.some((b) => b.cropId === id)) throw refuse(409, 'CROP_HAS_STOCK', 'This crop is still in stock. Sell or adjust it first.')
    c.isActive = false
    return c
  },
  reactivate: async (firmId, id) => {
    const c = demoOwn(firmId, id)
    c.isActive = true
    return c
  },
}

const source: Source = USE_BACKEND ? backend : demo
