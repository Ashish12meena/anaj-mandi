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
 * The detail carries the mandi's current standard settings. Editing them changes no firm: rules are
 * changed in place or removed, and the mandi shows "unpublished changes" until the admin publishes.
 * Publishing raises the version; firms that use the mandi then see "Updated standard charges
 * available" (STANDARD_RULE_TAKEN for a second rounding rule on one target or a second bag weight
 * for one crop; NOTHING_TO_PUBLISH when nothing changed since the last publish).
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
export type StandardChargeInput = {
  appliesTo: AppliesTo
  cropId: string | null
  nameEn: string
  nameHi: string
  basis: ChargeBasis
  rate: string
  treatment: ChargeTreatment
  /** Required when the firm pays. */
  expenseCategoryKey: string | null
  autoApply: boolean
}
export type StandardWeightInput = { cropId: string | null; basis: WeightBasis; value: string }
export type StandardRoundingInput = { target: RoundingTarget; precision: string; mode: RoundingMethod }
export type StandardBagInput = { cropId: string; kg: string }
export type StandardOptionsInput = { amountWeightBasis: AmountWeightBasis; partBag: PartBagRule }
export type StandardRuleKind = 'charge' | 'weight' | 'rounding' | 'bag'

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

/** A standard-settings change answers with the whole detail: show it at once, then refresh the list. */
async function detailChanged(result: Promise<AdminMandiDetail>): Promise<AdminMandiDetail> {
  const detail = await result
  queryClient.setQueryData(detailKey(detail.id), detail)
  await queryClient.invalidateQueries({ queryKey: LIST, exact: true })
  return detail
}

export const adminMandisApi = {
  /** `idempotencyKey`: one per Add mandi dialog, so a double tap adds one mandi. */
  create: (input: MandiInput, idempotencyKey: string) => changed(source.create(input, idempotencyKey)),
  update: (id: string, input: MandiInput) => changed(source.update(id, input)),
  setActive: (id: string, active: boolean) => changed(source.setActive(id, active)),
  setAppDefault: (id: string) => changed(source.setAppDefault(id)),
  /** `ruleId` null adds a rule; then `idempotencyKey` (one per dialog) makes a double tap add one. */
  saveCharge: (id: string, ruleId: string | null, input: StandardChargeInput, idempotencyKey: string) =>
    detailChanged(source.saveCharge(id, ruleId, input, idempotencyKey)),
  saveWeightRule: (id: string, ruleId: string | null, input: StandardWeightInput, idempotencyKey: string) =>
    detailChanged(source.saveWeightRule(id, ruleId, input, idempotencyKey)),
  saveRoundingRule: (id: string, ruleId: string | null, input: StandardRoundingInput, idempotencyKey: string) =>
    detailChanged(source.saveRoundingRule(id, ruleId, input, idempotencyKey)),
  saveBagWeight: (id: string, ruleId: string | null, input: StandardBagInput, idempotencyKey: string) =>
    detailChanged(source.saveBagWeight(id, ruleId, input, idempotencyKey)),
  removeRule: (id: string, kind: StandardRuleKind, ruleId: string) => detailChanged(source.removeRule(id, kind, ruleId)),
  setOptions: (id: string, input: StandardOptionsInput) => detailChanged(source.setOptions(id, input)),
  /** `idempotencyKey`: one per publish confirm, so a double tap publishes one version. */
  publish: (id: string, idempotencyKey: string) => detailChanged(source.publish(id, idempotencyKey)),
}

type Source = {
  list(): Promise<AdminMandi[]>
  get(id: string): Promise<AdminMandiDetail>
  create(input: MandiInput, idempotencyKey: string): Promise<AdminMandi>
  update(id: string, input: MandiInput): Promise<AdminMandi>
  setActive(id: string, active: boolean): Promise<AdminMandi>
  setAppDefault(id: string): Promise<AdminMandi>
  saveCharge(id: string, ruleId: string | null, input: StandardChargeInput, idempotencyKey: string): Promise<AdminMandiDetail>
  saveWeightRule(id: string, ruleId: string | null, input: StandardWeightInput, idempotencyKey: string): Promise<AdminMandiDetail>
  saveRoundingRule(id: string, ruleId: string | null, input: StandardRoundingInput, idempotencyKey: string): Promise<AdminMandiDetail>
  saveBagWeight(id: string, ruleId: string | null, input: StandardBagInput, idempotencyKey: string): Promise<AdminMandiDetail>
  removeRule(id: string, kind: StandardRuleKind, ruleId: string): Promise<AdminMandiDetail>
  setOptions(id: string, input: StandardOptionsInput): Promise<AdminMandiDetail>
  publish(id: string, idempotencyKey: string): Promise<AdminMandiDetail>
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
const upper = (v: string) => v.toUpperCase()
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

/** Wire bodies of the standard-settings calls: upper-case enums, decimals as strings. */
export const standardWire = {
  charge: (i: StandardChargeInput) => ({
    appliesTo: upper(i.appliesTo), cropId: i.cropId, nameEn: i.nameEn.trim(), nameHi: blank(i.nameHi), basis: upper(i.basis),
    rate: i.rate.trim(), treatment: upper(i.treatment),
    expenseCategoryKey: i.treatment === 'firm_pays' && i.expenseCategoryKey ? upper(i.expenseCategoryKey) : null, autoApply: i.autoApply,
  }),
  weight: (i: StandardWeightInput) => ({ cropId: i.cropId, basis: upper(i.basis), value: i.value.trim() }),
  rounding: (i: StandardRoundingInput) => ({ target: upper(i.target), precision: i.precision.trim(), mode: upper(i.mode) }),
  bag: (i: StandardBagInput) => ({ cropId: i.cropId, bagWeightKg: i.kg.trim() }),
  options: (i: StandardOptionsInput) => ({
    amountWeightBasis: upper(i.amountWeightBasis), partBagMode: upper(i.partBag.mode),
    partBagMinKg: i.partBag.mode === 'from_kg' ? (i.partBag.minKg ?? '').trim() : null,
  }),
}

const PATHS: Record<StandardRuleKind, string> = { charge: 'charges', weight: 'weight-rules', rounding: 'rounding-rules', bag: 'bag-weights' }

async function saveRule(id: string, kind: StandardRuleKind, ruleId: string | null, body: unknown, idempotencyKey: string) {
  const base = `/api/v1/admin/mandis/${id}/${PATHS[kind]}`
  return detailFromWire(ruleId === null
    ? await apiSend<DetailWire>('POST', base, body, { idempotencyKey })
    : await apiSend<DetailWire>('PUT', `${base}/${ruleId}`, body))
}

const backend: Source = {
  list: async () => (await apiGet<MandiWire[]>('/api/v1/admin/mandis')).map(fromWire),
  get: async (id) => detailFromWire(await apiGet<DetailWire>(`/api/v1/admin/mandis/${id}`)),
  create: async (input, idempotencyKey) =>
    fromWire(await apiSend<MandiWire>('POST', '/api/v1/admin/mandis', toWire(input), { idempotencyKey })),
  update: async (id, input) => fromWire(await apiSend<MandiWire>('PUT', `/api/v1/admin/mandis/${id}`, toWire(input))),
  setActive: async (id, active) =>
    fromWire(await apiSend<MandiWire>('POST', `/api/v1/admin/mandis/${id}/${active ? 'reactivate' : 'deactivate'}`)),
  setAppDefault: async (id) => fromWire(await apiSend<MandiWire>('PUT', '/api/v1/admin/mandis/app-default', { mandiId: id })),
  saveCharge: (id, ruleId, input, key) => saveRule(id, 'charge', ruleId, standardWire.charge(input), key),
  saveWeightRule: (id, ruleId, input, key) => saveRule(id, 'weight', ruleId, standardWire.weight(input), key),
  saveRoundingRule: (id, ruleId, input, key) => saveRule(id, 'rounding', ruleId, standardWire.rounding(input), key),
  saveBagWeight: (id, ruleId, input, key) => saveRule(id, 'bag', ruleId, standardWire.bag(input), key),
  removeRule: async (id, kind, ruleId) =>
    detailFromWire(await apiSend<DetailWire>('POST', `/api/v1/admin/mandis/${id}/${PATHS[kind]}/${ruleId}/remove`)),
  setOptions: async (id, input) =>
    detailFromWire(await apiSend<DetailWire>('PUT', `/api/v1/admin/mandis/${id}/settings`, standardWire.options(input))),
  publish: async (id, idempotencyKey) =>
    detailFromWire(await apiSend<DetailWire>('POST', `/api/v1/admin/mandis/${id}/publish`, undefined, { idempotencyKey })),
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

const invalid = (field: string, message: string) =>
  new ApiError(422, 'VALIDATION_FAILED', message, [{ field, code: 'INVALID', message }], null)
const decimalOk = (v: string, places: number) => new RegExp(`^\\d+(\\.\\d{1,${places}})?$`).test(v.trim())

/** Crops added on the demo Crops page are not in the sample list: they keep their id as the name. */
const demoSystemCrop = (id: string): CropRef => demoCrop(id)

/** Marks the mandi as having unpublished changes and answers with its detail. */
function demoEdited(m: AdminMandiDetail): AdminMandiDetail {
  m.hasUnpublishedChanges = true
  return { ...structuredClone(m), ...summary(m) }
}

function demoRule<T extends { id: string }>(rows: T[], ruleId: string): T {
  const row = rows.find((r) => r.id === ruleId)
  if (!row) throw refuse(404, 'RULE_NOT_FOUND', 'Rule not found.')
  return row
}

const demoId = () => `r${Date.now()}${Math.floor(Math.random() * 1000)}`

const demo: Source = {
  list: async () => sorted().map(summary),
  get: async (id) => {
    const m = demoFind(id)
    return { ...structuredClone(m), ...summary(m) }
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
  saveCharge: async (id, ruleId, i) => {
    const m = demoFind(id)
    if (!clean(i.nameEn)) throw invalid('nameEn', 'Enter a name.')
    if (!decimalOk(i.rate, 4) || (i.basis === 'percent' && Number(i.rate) > 100)) throw invalid('rate', 'Enter a rate.')
    if (i.treatment === 'firm_pays' && !i.expenseCategoryKey) throw invalid('expenseCategoryKey', 'Choose an expense category.')
    const values = {
      crop: i.cropId ? demoSystemCrop(i.cropId) : null, nameEn: clean(i.nameEn), nameHi: clean(i.nameHi) || null, basis: i.basis,
      rate: new Decimal(i.rate.trim()).toString(), treatment: i.treatment,
      expenseCategoryKey: i.treatment === 'firm_pays' ? i.expenseCategoryKey : null, autoApply: i.autoApply,
    }
    if (ruleId === null) {
      m.charges.push({ id: demoId(), appliesTo: i.appliesTo, sortOrder: m.charges.length + 1, ...values })
    } else {
      Object.assign(demoRule(m.charges, ruleId), values)
    }
    return demoEdited(m)
  },
  saveWeightRule: async (id, ruleId, i) => {
    const m = demoFind(id)
    if (!decimalOk(i.value, 4) || (i.basis === 'percent_of_gross' && Number(i.value) > 100)) throw invalid('value', 'Enter a value.')
    const values = { crop: i.cropId ? demoSystemCrop(i.cropId) : null, basis: i.basis, value: new Decimal(i.value.trim()).toString() }
    if (ruleId === null) m.weightRules.push({ id: demoId(), ...values })
    else Object.assign(demoRule(m.weightRules, ruleId), values)
    return demoEdited(m)
  },
  saveRoundingRule: async (id, ruleId, i) => {
    const m = demoFind(id)
    if (!decimalOk(i.precision, 4) || Number(i.precision) <= 0) throw invalid('precision', 'Enter a precision above 0.')
    const precision = new Decimal(i.precision.trim()).toString()
    if (ruleId === null) {
      if (m.roundingRules.some((r) => r.target === i.target)) {
        throw refuse(409, 'STANDARD_RULE_TAKEN', 'This mandi already has a standard rule for that. Change that rule instead.')
      }
      m.roundingRules.push({ id: demoId(), target: i.target, precision, mode: i.mode })
    } else {
      Object.assign(demoRule(m.roundingRules, ruleId), { precision, mode: i.mode })
    }
    return demoEdited(m)
  },
  saveBagWeight: async (id, ruleId, i) => {
    const m = demoFind(id)
    if (!decimalOk(i.kg, 3) || Number(i.kg) <= 0 || Number(i.kg) > 1000) throw invalid('bagWeightKg', 'Enter a bag weight.')
    const kg = new Decimal(i.kg.trim()).toString()
    if (ruleId === null) {
      const crop = demoSystemCrop(i.cropId)
      if (m.bagWeights.some((b) => b.crop.id === crop.id)) {
        throw refuse(409, 'STANDARD_RULE_TAKEN', 'This mandi already has a standard rule for that. Change that rule instead.')
      }
      m.bagWeights.push({ id: demoId(), crop, kg })
    } else {
      demoRule(m.bagWeights, ruleId).kg = kg
    }
    return demoEdited(m)
  },
  removeRule: async (id, kind, ruleId) => {
    const m = demoFind(id)
    if (kind === 'charge') {
      demoRule(m.charges, ruleId)
      if (m.isAppDefault && m.charges.length === 1) {
        throw refuse(409, 'MANDI_IS_APP_DEFAULT', 'This is the app default mandi. It must keep at least one charge.')
      }
      m.charges = m.charges.filter((c) => c.id !== ruleId)
    } else if (kind === 'weight') {
      demoRule(m.weightRules, ruleId)
      m.weightRules = m.weightRules.filter((r) => r.id !== ruleId)
    } else if (kind === 'rounding') {
      demoRule(m.roundingRules, ruleId)
      m.roundingRules = m.roundingRules.filter((r) => r.id !== ruleId)
    } else {
      demoRule(m.bagWeights, ruleId)
      m.bagWeights = m.bagWeights.filter((r) => r.id !== ruleId)
    }
    return demoEdited(m)
  },
  setOptions: async (id, i) => {
    const m = demoFind(id)
    if (i.partBag.mode === 'from_kg' && !(decimalOk(i.partBag.minKg ?? '', 3) && Number(i.partBag.minKg) > 0)) {
      throw invalid('partBagMinKg', 'Enter a weight above 0.')
    }
    const partBag: PartBagRule = i.partBag.mode === 'from_kg'
      ? { mode: 'from_kg', minKg: new Decimal(i.partBag.minKg!.trim()).toString() } : { mode: i.partBag.mode }
    if (m.amountWeightBasis === i.amountWeightBasis && JSON.stringify(m.partBag) === JSON.stringify(partBag)) {
      return { ...structuredClone(m), ...summary(m) }
    }
    m.amountWeightBasis = i.amountWeightBasis
    m.partBag = partBag
    return demoEdited(m)
  },
  publish: async (id) => {
    const m = demoFind(id)
    if (!m.active) throw refuse(409, 'MANDI_INACTIVE', 'This mandi is inactive. Activate it first.')
    if (m.charges.length === 0) throw refuse(409, 'MANDI_NOT_SET_UP', 'This mandi has no standard charges yet.')
    if (!m.hasUnpublishedChanges) throw refuse(409, 'NOTHING_TO_PUBLISH', 'There are no changes to publish since the last time.')
    m.publishedVersion += 1
    m.publishedOn = new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' })
    m.hasUnpublishedChanges = false
    return { ...structuredClone(m), ...summary(m) }
  },
}

const source: Source = USE_BACKEND ? backend : demo
