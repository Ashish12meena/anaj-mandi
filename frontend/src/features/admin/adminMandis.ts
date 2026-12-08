import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import type { ChargeBasis, ChargeTreatment, PartBagRule, RoundingMethod, RoundingTarget } from '@/features/purchases/calculation/purchaseCalculation'
import type { AmountWeightBasis, AppliesTo, WeightBasis } from '@/features/settings/mandis'
import { appDefaultMandiId, supportedMandis as sampleMandis, systemCrops as sampleCrops } from '@/mocks/admin'

/**
 * Supported mandis kept by the platform admin (PRD 4.8, 5.1), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/admin/mandis. English name, district and state are required and together
 *   unique (MANDI_NAME_TAKEN). The app default must be active (MANDI_INACTIVE) and have standard
 *   charges (MANDI_NOT_SET_UP), and cannot be deactivated (MANDI_IS_APP_DEFAULT).
 * - Demo: the sample mandis in this browser tab, with the same rules and error codes.
 *
 * The detail carries the mandi's current standard settings (read here; edited from step 3 of the
 * admin area, docs/plan.md).
 */

export type AdminMandi = {
  id: string
  name_en: string
  name_hi: string | null
  district: string
  state: string
  active: boolean
  isAppDefault: boolean
  /** Last published version of the standard settings; 0 = never published. */
  publishedVersion: number
  /** yyyy-mm-dd (India) of the last publish; null = never. */
  publishedOn: string | null
  hasUnpublishedChanges: boolean
  purchaseCharges: number
  saleCharges: number
  /** How many firms have added this mandi. A count only: the admin never sees which firms. */
  firmsUsing: number
}
export type CropRef = { id: string; name_en: string; name_hi: string | null }
export type AdminCharge = {
  id: string
  appliesTo: AppliesTo
  /** null = all crops */
  crop: CropRef | null
  nameEn: string
  nameHi: string | null
  basis: ChargeBasis
  /** Decimal string */
  rate: string
  treatment: ChargeTreatment
  expenseCategoryKey: string | null
  autoApply: boolean
  sortOrder: number
}
export type AdminWeightRule = { id: string; crop: CropRef | null; basis: WeightBasis; value: string }
export type AdminRoundingRule = { id: string; target: RoundingTarget; precision: string; mode: RoundingMethod }
export type AdminBagWeight = { id: string; crop: CropRef; kg: string }
export type AdminMandiDetail = AdminMandi & {
  amountWeightBasis: AmountWeightBasis
  partBag: PartBagRule
  charges: AdminCharge[]
  weightRules: AdminWeightRule[]
  roundingRules: AdminRoundingRule[]
  bagWeights: AdminBagWeight[]
}
export type MandiInput = { nameEn: string; nameHi: string; district: string; state: string }

const LIST = ['admin-mandis'] as const
const detailKey = (id: string) => ['admin-mandis', id] as const

/** Active first, then by English name. */
export function useAdminMandis() {
  return useQuery({ queryKey: LIST, queryFn: () => source.list() })
}

export function useAdminMandi(id: string | undefined) {
  return useQuery({ queryKey: detailKey(id ?? ''), queryFn: () => source.get(id!), enabled: id !== undefined, retry: false })
}

/** Any change can move counts and the default badge: refresh the list and every open detail. */
async function changed<T>(result: Promise<T>): Promise<T> {
  const value = await result
  await queryClient.invalidateQueries({ queryKey: LIST })
  return value
}

export const adminMandisApi = {
  /** `idempotencyKey`: one per Add mandi dialog, so a double tap adds one mandi. */
  create: (input: MandiInput, idempotencyKey: string) => changed(source.create(input, idempotencyKey)),
  update: (id: string, input: MandiInput) => changed(source.update(id, input)),
  setActive: (id: string, active: boolean) => changed(source.setActive(id, active)),
  setAppDefault: (id: string) => changed(source.setAppDefault(id)),
}

type Source = {
  list(): Promise<AdminMandi[]>
  get(id: string): Promise<AdminMandiDetail>
  create(input: MandiInput, idempotencyKey: string): Promise<AdminMandi>
  update(id: string, input: MandiInput): Promise<AdminMandi>
  setActive(id: string, active: boolean): Promise<AdminMandi>
  setAppDefault(id: string): Promise<AdminMandi>
}

// ====================================================================== backend

type MandiWire = {
  id: string; nameEn: string; nameHi: string | null; district: string | null; state: string | null; isActive: boolean
  isAppDefault: boolean; publishedVersion: number; publishedAt: string | null; hasUnpublishedChanges: boolean
  purchaseCharges: number; saleCharges: number; firmsUsing: number
}
type CropWire = { id: string; nameEn: string; nameHi: string | null }
type DetailWire = {
  mandi: MandiWire
  amountWeightBasis: string
  partBagMode: string
  partBagMinKg: string | null
  charges: {
    id: string; appliesTo: string; crop: CropWire | null; nameEn: string; nameHi: string | null; basis: string; rate: string
    treatment: string; expenseCategoryKey: string | null; autoApply: boolean; sortOrder: number
  }[]
  weightRules: { id: string; crop: CropWire | null; basis: string; value: string }[]
  roundingRules: { id: string; target: string; precision: string; mode: string }[]
  bagWeights: { id: string; crop: CropWire; bagWeightKg: string }[]
}

const lower = <T extends string>(v: string) => v.toLowerCase() as T
const plain = (v: string) => new Decimal(v).toString()
const indiaDate = (iso: string) => new Date(iso).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' })
const cropFromWire = (c: CropWire): CropRef => ({ id: c.id, name_en: c.nameEn, name_hi: c.nameHi })

const fromWire = (m: MandiWire): AdminMandi => ({
  id: m.id, name_en: m.nameEn, name_hi: m.nameHi, district: m.district ?? '', state: m.state ?? '', active: m.isActive,
  isAppDefault: m.isAppDefault, publishedVersion: m.publishedVersion,
  publishedOn: m.publishedAt === null ? null : indiaDate(m.publishedAt), hasUnpublishedChanges: m.hasUnpublishedChanges,
  purchaseCharges: m.purchaseCharges, saleCharges: m.saleCharges, firmsUsing: m.firmsUsing,
})

const detailFromWire = (d: DetailWire): AdminMandiDetail => ({
  ...fromWire(d.mandi),
  amountWeightBasis: lower<AmountWeightBasis>(d.amountWeightBasis),
  partBag: d.partBagMinKg === null
    ? { mode: lower<PartBagRule['mode']>(d.partBagMode) }
    : { mode: lower<PartBagRule['mode']>(d.partBagMode), minKg: plain(d.partBagMinKg) },
  charges: d.charges.map((c) => ({
    id: c.id, appliesTo: lower<AppliesTo>(c.appliesTo), crop: c.crop && cropFromWire(c.crop), nameEn: c.nameEn, nameHi: c.nameHi,
    basis: lower<ChargeBasis>(c.basis), rate: plain(c.rate), treatment: lower<ChargeTreatment>(c.treatment),
    expenseCategoryKey: c.expenseCategoryKey && c.expenseCategoryKey.toLowerCase(), autoApply: c.autoApply, sortOrder: c.sortOrder,
  })),
  weightRules: d.weightRules.map((w) => ({ id: w.id, crop: w.crop && cropFromWire(w.crop), basis: lower<WeightBasis>(w.basis), value: plain(w.value) })),
  roundingRules: d.roundingRules.map((r) => ({
    id: r.id, target: lower<RoundingTarget>(r.target), precision: plain(r.precision), mode: lower<RoundingMethod>(r.mode),
  })),
  bagWeights: d.bagWeights.map((b) => ({ id: b.id, crop: cropFromWire(b.crop), kg: plain(b.bagWeightKg) })),
})

const blank = (v: string) => (v.trim() === '' ? null : v.trim())
const toWire = (i: MandiInput) => ({ nameEn: i.nameEn.trim(), nameHi: blank(i.nameHi), district: i.district.trim(), state: i.state.trim() })

const backend: Source = {
  list: async () => (await apiGet<MandiWire[]>('/api/v1/admin/mandis')).map(fromWire),
  get: async (id) => detailFromWire(await apiGet<DetailWire>(`/api/v1/admin/mandis/${id}`)),
  create: async (input, idempotencyKey) =>
    fromWire(await apiSend<MandiWire>('POST', '/api/v1/admin/mandis', toWire(input), { idempotencyKey })),
  update: async (id, input) => fromWire(await apiSend<MandiWire>('PUT', `/api/v1/admin/mandis/${id}`, toWire(input))),
  setActive: async (id, active) =>
    fromWire(await apiSend<MandiWire>('POST', `/api/v1/admin/mandis/${id}/${active ? 'reactivate' : 'deactivate'}`)),
  setAppDefault: async (id) => fromWire(await apiSend<MandiWire>('PUT', '/api/v1/admin/mandis/app-default', { mandiId: id })),
}

// ====================================================================== demo

const demoCrop = (id: string): CropRef => {
  const c = sampleCrops.find((x) => x.id === id)
  return { id, name_en: c?.name_en ?? id, name_hi: c?.name_hi ?? null }
}

const demoMandis: AdminMandiDetail[] = sampleMandis.map((m) => ({
  id: m.id, name_en: m.name_en, name_hi: m.name_hi || null, district: m.district, state: m.state, active: m.active,
  isAppDefault: m.id === appDefaultMandiId, publishedVersion: m.publishedOn ? 1 : 0, publishedOn: m.publishedOn,
  hasUnpublishedChanges: false, purchaseCharges: 0, saleCharges: 0, firmsUsing: m.firmsUsing,
  amountWeightBasis: 'net_weight', partBag: m.partBag,
  charges: m.charges.map((c, i) => ({
    id: c.id, appliesTo: c.appliesTo, crop: null, nameEn: c.nameEn, nameHi: c.nameHi || null, basis: c.basis, rate: c.rate,
    treatment: c.treatment, expenseCategoryKey: c.treatment === 'firm_pays' ? 'weighment' : null, autoApply: c.autoApply, sortOrder: i + 1,
  })),
  weightRules: m.weightRules.map((w) => ({
    id: w.id, crop: w.cropId ? demoCrop(w.cropId) : null, basis: w.basis === 'percent' ? 'percent_of_gross' : w.basis, value: w.value,
  })),
  roundingRules: [],
  bagWeights: m.bagWeights.map((b) => ({ id: `${m.id}-${b.cropId}`, crop: demoCrop(b.cropId), kg: b.kg })),
}))

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const clean = (s: string) => s.trim().replace(/\s+/g, ' ')

function summary(m: AdminMandiDetail): AdminMandi {
  const { amountWeightBasis: _a, partBag: _p, charges, weightRules: _w, roundingRules: _r, bagWeights: _b, ...rest } = m
  return {
    ...rest,
    purchaseCharges: charges.filter((c) => c.appliesTo === 'purchase').length,
    saleCharges: charges.filter((c) => c.appliesTo === 'sale').length,
  }
}

function demoFind(id: string): AdminMandiDetail {
  const mandi = demoMandis.find((m) => m.id === id)
  if (!mandi) throw refuse(404, 'MANDI_NOT_FOUND', 'This mandi is not available.')
  return mandi
}

function demoDetails(input: MandiInput, exceptId?: string) {
  const v = { nameEn: clean(input.nameEn), nameHi: clean(input.nameHi), district: clean(input.district), state: clean(input.state) }
  if (!v.nameEn || !v.district || !v.state) throw refuse(422, 'VALIDATION_FAILED', 'Enter the name, district and state.')
  const same = (a: string, b: string) => a.toLowerCase() === b.toLowerCase()
  if (demoMandis.some((m) => m.id !== exceptId && same(m.name_en, v.nameEn) && same(m.district, v.district) && same(m.state, v.state))) {
    throw refuse(409, 'MANDI_NAME_TAKEN', 'A mandi with this name, district and state already exists.')
  }
  return v
}

const sorted = () =>
  [...demoMandis].sort((a, b) => Number(b.active) - Number(a.active) || a.name_en.localeCompare(b.name_en))

const demo: Source = {
  list: async () => sorted().map(summary),
  get: async (id) => {
    const m = demoFind(id)
    return { ...m, ...summary(m) }
  },
  create: async (input) => {
    const v = demoDetails(input)
    const mandi: AdminMandiDetail = {
      id: `m${Date.now()}`, name_en: v.nameEn, name_hi: v.nameHi || null, district: v.district, state: v.state, active: true,
      isAppDefault: false, publishedVersion: 0, publishedOn: null, hasUnpublishedChanges: false, purchaseCharges: 0,
      saleCharges: 0, firmsUsing: 0, amountWeightBasis: 'net_weight', partBag: { mode: 'never' }, charges: [], weightRules: [],
      roundingRules: [], bagWeights: [],
    }
    demoMandis.push(mandi)
    return summary(mandi)
  },
  update: async (id, input) => {
    const m = demoFind(id)
    const v = demoDetails(input, id)
    Object.assign(m, { name_en: v.nameEn, name_hi: v.nameHi || null, district: v.district, state: v.state })
    return summary(m)
  },
  setActive: async (id, active) => {
    const m = demoFind(id)
    if (!active && m.isAppDefault) {
      throw refuse(409, 'MANDI_IS_APP_DEFAULT', 'This is the app default mandi. Choose another default before deactivating it.')
    }
    m.active = active
    return summary(m)
  },
  setAppDefault: async (id) => {
    const m = demoFind(id)
    if (!m.active) throw refuse(409, 'MANDI_INACTIVE', 'This mandi is inactive. Activate it first.')
    if (m.charges.length === 0) throw refuse(409, 'MANDI_NOT_SET_UP', 'This mandi has no standard charges yet.')
    demoMandis.forEach((x) => { x.isAppDefault = x.id === id })
    return summary(m)
  },
}

const source: Source = USE_BACKEND ? backend : demo
