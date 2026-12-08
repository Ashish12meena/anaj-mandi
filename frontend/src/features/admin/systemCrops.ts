import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { systemCrops as sampleCrops } from '@/mocks/admin'

/**
 * System crops kept by the platform admin (PRD 4.8, 6), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/admin/crops. English and Hindi names are both required; the English name
 *   is unique among system crops, ignoring case (CROP_NAME_TAKEN). Deactivating hides the crop
 *   from firms' new entries.
 * - Demo: the sample crops in this browser tab, with the same rules and error codes.
 */

export type SystemCrop = { id: string; name_en: string; name_hi: string; active: boolean }
export type SystemCropInput = { nameEn: string; nameHi: string }

const KEY = ['admin-crops'] as const

/** Active first, then by English name. */
export function useSystemCrops() {
  return useQuery({ queryKey: KEY, queryFn: () => source.list() })
}

async function changed<T>(result: Promise<T>): Promise<T> {
  const value = await result
  await queryClient.invalidateQueries({ queryKey: KEY })
  return value
}

export const systemCropsApi = {
  /** `idempotencyKey`: one per Add crop dialog, so a double tap adds one crop. */
  create: (input: SystemCropInput, idempotencyKey: string) => changed(source.create(input, idempotencyKey)),
  rename: (id: string, input: SystemCropInput) => changed(source.rename(id, input)),
  setActive: (id: string, active: boolean) => changed(source.setActive(id, active)),
}

type Source = {
  list(): Promise<SystemCrop[]>
  create(input: SystemCropInput, idempotencyKey: string): Promise<SystemCrop>
  rename(id: string, input: SystemCropInput): Promise<SystemCrop>
  setActive(id: string, active: boolean): Promise<SystemCrop>
}

// ====================================================================== backend

type SystemCropWire = { id: string; nameEn: string; nameHi: string; isActive: boolean }

const fromWire = (c: SystemCropWire): SystemCrop => ({ id: c.id, name_en: c.nameEn, name_hi: c.nameHi, active: c.isActive })
const toWire = (i: SystemCropInput) => ({ nameEn: i.nameEn.trim(), nameHi: i.nameHi.trim() })

const backend: Source = {
  list: async () => (await apiGet<SystemCropWire[]>('/api/v1/admin/crops')).map(fromWire),
  create: async (input, idempotencyKey) =>
    fromWire(await apiSend<SystemCropWire>('POST', '/api/v1/admin/crops', toWire(input), { idempotencyKey })),
  rename: async (id, input) => fromWire(await apiSend<SystemCropWire>('PUT', `/api/v1/admin/crops/${id}`, toWire(input))),
  setActive: async (id, active) =>
    fromWire(await apiSend<SystemCropWire>('POST', `/api/v1/admin/crops/${id}/${active ? 'reactivate' : 'deactivate'}`)),
}

// ====================================================================== demo

const demoCrops: SystemCrop[] = sampleCrops.map((c) => ({ ...c }))

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const clean = (s: string) => s.trim().replace(/\s+/g, ' ')

function demoNames(input: SystemCropInput, exceptId?: string) {
  const nameEn = clean(input.nameEn)
  const nameHi = clean(input.nameHi)
  if (nameEn === '' || nameHi === '') throw refuse(422, 'VALIDATION_FAILED', 'Enter both names.')
  if (demoCrops.some((c) => c.id !== exceptId && c.name_en.toLowerCase() === nameEn.toLowerCase())) {
    throw refuse(409, 'CROP_NAME_TAKEN', 'A crop with this name already exists.')
  }
  return { nameEn, nameHi }
}

function demoFind(id: string): SystemCrop {
  const crop = demoCrops.find((c) => c.id === id)
  if (!crop) throw refuse(404, 'CROP_NOT_FOUND', 'Crop not found.')
  return crop
}

const sorted = () =>
  [...demoCrops].sort((a, b) => Number(b.active) - Number(a.active) || a.name_en.localeCompare(b.name_en))

const demo: Source = {
  list: async () => sorted().map((c) => ({ ...c })),
  create: async (input) => {
    const { nameEn, nameHi } = demoNames(input)
    const crop: SystemCrop = { id: `c${Date.now()}`, name_en: nameEn, name_hi: nameHi, active: true }
    demoCrops.push(crop)
    return { ...crop }
  },
  rename: async (id, input) => {
    const crop = demoFind(id)
    const { nameEn, nameHi } = demoNames(input, id)
    crop.name_en = nameEn
    crop.name_hi = nameHi
    return { ...crop }
  },
  setActive: async (id, active) => {
    const crop = demoFind(id)
    crop.active = active
    return { ...crop }
  },
}

const source: Source = USE_BACKEND ? backend : demo
