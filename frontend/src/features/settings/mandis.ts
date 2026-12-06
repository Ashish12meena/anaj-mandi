import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import type { ChargeBasis, ChargeTreatment, PartBagRule, RoundingMethod, RoundingTarget } from '@/features/purchases/calculation/purchaseCalculation'
import { crops as demoCropList, currentUser, firms as demoFirms, mandis as demoMandiList, TODAY } from '@/mocks/data'
import { EXPENSE_CATEGORIES } from '@/mocks/money'
import { bagWeights as demoBagWeights, chargeVersions, firmMandis as demoFirmMandis, weightRules as demoWeightRules } from '@/mocks/settings'

/**
 * The firm's mandis and their settings (PRD 5), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/firm-mandis. A firm mandi is addressed by the mandi's id. Every rule is
 *   effective-dated: changing one ends it the day before the new date and starts a new rule, so
 *   past bills keep their figures. Dates must be after the lock date (RULE_DATE_LOCKED). Only an
 *   owner changes anything (OWNER_ONLY).
 * - Demo: the sample mandis in this browser tab, with the same rules and error codes.
 */

export type WeightBasis = 'per_bag_kg' | 'per_quintal_kg' | 'percent_of_gross'
export type AmountWeightBasis = 'net_weight' | 'gross_weight'
export type AppliesTo = 'purchase' | 'sale'
/** The rules that can be stopped from a date; a bag weight is ended by setting none. */
export type RuleKind = 'charge' | 'weight' | 'rounding'

export type FirmMandi = {
  id: string
  name_en: string
  name_hi: string | null
  city: string
  district: string
  state: string
  isDefault: boolean
  /** yyyy-mm-dd */
  addedOn: string
  amountWeightBasis: AmountWeightBasis
  partBag: PartBagRule
  /** "Updated standard charges available": when the platform published them; null = none. */
  standardUpdateAt: string | null
  /** false = the platform deactivated the mandi; the firm keeps using it. */
  mandiActive: boolean
}
export type SupportedMandi = { id: string; name_en: string; name_hi: string | null; district: string; state: string }
export type FirmMandiList = { myRole: Role; mandis: FirmMandi[]; available: SupportedMandi[] }

export type CropRef = { id: string; name_en: string; name_hi: string | null }
/** Dates are yyyy-mm-dd; `to` null = open-ended. isActive false = replaced by a rule starting the same day. */
type Dated = { id: string; from: string; to: string | null; isActive: boolean; fromStandard: boolean }
export type ChargeRule = Dated & {
  appliesTo: AppliesTo
  /** null = all crops */
  crop: CropRef | null
  nameEn: string
  nameHi: string | null
  basis: ChargeBasis
  /** Decimal string */
  rate: string
  treatment: ChargeTreatment
  expenseCategoryId: string | null
  autoApply: boolean
  sortOrder: number
}
export type WeightRule = Dated & { crop: CropRef | null; basis: WeightBasis; value: string }
export type RoundingRule = Dated & { target: RoundingTarget; precision: string; mode: RoundingMethod }
export type BagWeightRule = Dated & { crop: CropRef; kg: string }
export type ExpenseCategoryOption = { id: string; name_en: string; name_hi: string | null; systemKey: string | null; isActive: boolean }
export type MandiRules = {
  myRole: Role
  mandiId: string
  /** The business date (India). */
  today: string
  lockDate: string | null
  charges: ChargeRule[]
  weightRules: WeightRule[]
  roundingRules: RoundingRule[]
  bagWeights: BagWeightRule[]
  expenseCategories: ExpenseCategoryOption[]
}
/** One line of a standard update: the firm's rule now and the new standard (either may be missing). */
export type Change<T> = { current: T | null; standard: T | null }
export type StandardUpdate = {
  version: number
  appliedVersion: number
  publishedAt: string | null
  charges: Change<ChargeRule>[]
  weightRules: Change<WeightRule>[]
  roundingRules: Change<RoundingRule>[]
  bagWeights: Change<BagWeightRule>[]
}

export type ChargeInput = {
  appliesTo: AppliesTo
  cropId: string | null
  nameEn: string
  nameHi: string
  basis: ChargeBasis
  rate: string
  treatment: ChargeTreatment
  expenseCategoryId: string | null
  autoApply: boolean
  from: string
}
export type WeightInput = { cropId: string | null; basis: WeightBasis; value: string; from: string }
export type RoundingInput = { target: RoundingTarget; precision: string; mode: RoundingMethod; from: string }
export type OptionsInput = { amountWeightBasis: AmountWeightBasis; partBag: PartBagRule }

/** Current = active and still in force on `today` (or later); the rest is history. */
export function isCurrent(r: Pick<Dated, 'to' | 'isActive'>, today: string): boolean {
  return r.isActive && (r.to === null || r.to >= today)
}

/** yyyy-mm-dd minus one day. */
export function dayBefore(date: string): string {
  const d = new Date(`${date}T00:00:00Z`)
  d.setUTCDate(d.getUTCDate() - 1)
  return d.toISOString().slice(0, 10)
}

/** The first date a rule may start: after the lock date (and never in the past by default). */
export function firstOpenDate(today: string, lockDate: string | null): string {
  if (!lockDate || lockDate < today) return today
  const d = new Date(`${lockDate}T00:00:00Z`)
  d.setUTCDate(d.getUTCDate() + 1)
  return d.toISOString().slice(0, 10)
}

const listKey = (firmId: string | undefined) => ['firm-mandis', firmId] as const
const rulesKey = (firmId: string | undefined, mandiId: string | undefined) => ['mandi-rules', firmId, mandiId] as const
const updateKey = (firmId: string | undefined, mandiId: string | undefined) => ['mandi-standard-update', firmId, mandiId] as const

export function useFirmMandis(firmId: string | undefined) {
  return useQuery({ queryKey: listKey(firmId), queryFn: () => source.list(firmId!), enabled: firmId !== undefined })
}

export function useMandiRules(firmId: string | undefined, mandiId: string | undefined) {
  return useQuery({
    queryKey: rulesKey(firmId, mandiId), queryFn: () => source.rules(firmId!, mandiId!),
    enabled: firmId !== undefined && mandiId !== undefined,
  })
}

/** Only fetched while the owner reviews it. */
export function useStandardUpdate(firmId: string | undefined, mandiId: string | undefined, enabled: boolean) {
  return useQuery({
    queryKey: updateKey(firmId, mandiId), queryFn: () => source.standardUpdate(firmId!, mandiId!),
    enabled: enabled && firmId !== undefined && mandiId !== undefined,
  })
}

/** A list-level change: the mandi cards and the firm settings (default mandi) read it. */
async function listChanged<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: listKey(firmId) }),
    queryClient.invalidateQueries({ queryKey: ['firm-settings', firmId] }),
  ])
  return value
}

/** A rules change: the server answers with every rule of the mandi. */
async function rulesChanged(firmId: string, mandiId: string, result: Promise<MandiRules>): Promise<MandiRules> {
  const rules = await result
  queryClient.setQueryData(rulesKey(firmId, mandiId), rules)
  return rules
}

export const mandisApi = {
  add: (firmId: string, mandiId: string) => listChanged(firmId, source.add(firmId, mandiId)),
  setDefault: (firmId: string, mandiId: string) => listChanged(firmId, source.setDefault(firmId, mandiId)),
  setOptions: (firmId: string, mandiId: string, input: OptionsInput) => listChanged(firmId, source.setOptions(firmId, mandiId, input)),
  /** ruleId null = add; otherwise the rule ends the day before input.from and the new terms start. */
  saveCharge: (firmId: string, mandiId: string, ruleId: string | null, input: ChargeInput) =>
    rulesChanged(firmId, mandiId, source.saveCharge(firmId, mandiId, ruleId, input)),
  saveWeightRule: (firmId: string, mandiId: string, ruleId: string | null, input: WeightInput) =>
    rulesChanged(firmId, mandiId, source.saveWeightRule(firmId, mandiId, ruleId, input)),
  saveRoundingRule: (firmId: string, mandiId: string, ruleId: string | null, input: RoundingInput) =>
    rulesChanged(firmId, mandiId, source.saveRoundingRule(firmId, mandiId, ruleId, input)),
  /** `from` is the first day without the rule. */
  endRule: (firmId: string, mandiId: string, kind: RuleKind, ruleId: string, from: string) =>
    rulesChanged(firmId, mandiId, source.endRule(firmId, mandiId, kind, ruleId, from)),
  /** kg "" = no bag weight for this crop in this mandi from that date. */
  setBagWeight: (firmId: string, mandiId: string, cropId: string, kg: string, from: string) =>
    rulesChanged(firmId, mandiId, source.setBagWeight(firmId, mandiId, cropId, kg, from)),
  async applyStandardUpdate(firmId: string, mandiId: string, from: string): Promise<MandiRules> {
    const rules = await rulesChanged(firmId, mandiId, source.applyStandardUpdate(firmId, mandiId, from))
    queryClient.removeQueries({ queryKey: updateKey(firmId, mandiId) })
    await queryClient.invalidateQueries({ queryKey: listKey(firmId) })
    return rules
  },
}

type Source = {
  list(firmId: string): Promise<FirmMandiList>
  add(firmId: string, mandiId: string): Promise<FirmMandi>
  setDefault(firmId: string, mandiId: string): Promise<FirmMandi>
  setOptions(firmId: string, mandiId: string, input: OptionsInput): Promise<FirmMandi>
  rules(firmId: string, mandiId: string): Promise<MandiRules>
  saveCharge(firmId: string, mandiId: string, ruleId: string | null, input: ChargeInput): Promise<MandiRules>
  saveWeightRule(firmId: string, mandiId: string, ruleId: string | null, input: WeightInput): Promise<MandiRules>
  saveRoundingRule(firmId: string, mandiId: string, ruleId: string | null, input: RoundingInput): Promise<MandiRules>
  endRule(firmId: string, mandiId: string, kind: RuleKind, ruleId: string, from: string): Promise<MandiRules>
  setBagWeight(firmId: string, mandiId: string, cropId: string, kg: string, from: string): Promise<MandiRules>
  standardUpdate(firmId: string, mandiId: string): Promise<StandardUpdate>
  applyStandardUpdate(firmId: string, mandiId: string, from: string): Promise<MandiRules>
}

/** "1.2500" → "1.25"; anything else as typed (the server validates). */
const decimal = (typed: string) => (/^\d+(\.\d+)?$/.test(typed.trim()) ? new Decimal(typed.trim()).toString() : typed.trim())
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

type CropWire = { id: string; nameEn: string; nameHi: string | null } | null
type DatedWire = { id: string | null; effectiveFrom: string | null; effectiveTo: string | null; isActive: boolean; fromStandard: boolean }
type ChargeWire = DatedWire & {
  appliesTo: 'PURCHASE' | 'SALE'; crop: CropWire; nameEn: string; nameHi: string | null; basis: string; rate: string
  treatment: string; expenseCategoryId: string | null; autoApply: boolean; sortOrder: number
}
type WeightWire = DatedWire & { crop: CropWire; basis: string; value: string }
type RoundingWire = DatedWire & { target: string; precision: string; mode: string }
type BagWire = DatedWire & { crop: CropWire; bagWeightKg: string }
type RulesWire = {
  myRole: 'OWNER' | 'STAFF'; mandiId: string; today: string; lockDate: string | null
  charges: ChargeWire[]; weightRules: WeightWire[]; roundingRules: RoundingWire[]; bagWeights: BagWire[]
  expenseCategories: { id: string; nameEn: string; nameHi: string | null; systemKey: string | null; isActive: boolean }[]
}
type FirmMandiWire = {
  id: string; nameEn: string; nameHi: string | null; city: string | null; district: string | null; state: string | null
  isDefault: boolean; addedOn: string; amountWeightBasis: 'NET_WEIGHT' | 'GROSS_WEIGHT'
  partBagMode: 'NEVER' | 'ANY_WEIGHT' | 'FROM_KG'; partBagMinKg: string | null
  standardUpdateAvailable: boolean; standardPublishedAt: string | null; mandiActive: boolean
}
type ChangeWire<T> = { current: T | null; standard: T | null }

const lower = <T extends string>(v: string) => v.toLowerCase() as T
const crop = (c: CropWire): CropRef | null => (c ? { id: c.id, name_en: c.nameEn, name_hi: c.nameHi } : null)
const dated = (r: DatedWire) => ({ id: r.id ?? '', from: r.effectiveFrom ?? '', to: r.effectiveTo, isActive: r.isActive, fromStandard: r.fromStandard })
const chargeFrom = (r: ChargeWire): ChargeRule => ({
  ...dated(r), appliesTo: lower(r.appliesTo), crop: crop(r.crop), nameEn: r.nameEn, nameHi: r.nameHi, basis: lower(r.basis),
  rate: r.rate, treatment: lower(r.treatment), expenseCategoryId: r.expenseCategoryId, autoApply: r.autoApply, sortOrder: r.sortOrder,
})
const weightFrom = (r: WeightWire): WeightRule => ({ ...dated(r), crop: crop(r.crop), basis: lower(r.basis), value: r.value })
const roundingFrom = (r: RoundingWire): RoundingRule => ({ ...dated(r), target: lower(r.target), precision: r.precision, mode: lower(r.mode) })
const bagFrom = (r: BagWire): BagWeightRule => ({ ...dated(r), crop: crop(r.crop)!, kg: r.bagWeightKg })
const change = <W, T>(c: ChangeWire<W>, map: (w: W) => T): Change<T> => ({
  current: c.current ? map(c.current) : null, standard: c.standard ? map(c.standard) : null,
})

function rulesFrom(w: RulesWire): MandiRules {
  return {
    myRole: w.myRole === 'OWNER' ? 'owner' : 'staff', mandiId: w.mandiId, today: w.today, lockDate: w.lockDate,
    charges: w.charges.map(chargeFrom), weightRules: w.weightRules.map(weightFrom),
    roundingRules: w.roundingRules.map(roundingFrom), bagWeights: w.bagWeights.map(bagFrom),
    expenseCategories: w.expenseCategories.map((c) => ({
      id: c.id, name_en: c.nameEn, name_hi: c.nameHi, systemKey: c.systemKey ? c.systemKey.toLowerCase() : null, isActive: c.isActive,
    })),
  }
}

function firmMandiFrom(m: FirmMandiWire): FirmMandi {
  const mode = lower<PartBagRule['mode']>(m.partBagMode)
  return {
    id: m.id, name_en: m.nameEn, name_hi: m.nameHi, city: m.city ?? '', district: m.district ?? '', state: m.state ?? '',
    isDefault: m.isDefault, addedOn: m.addedOn, amountWeightBasis: lower(m.amountWeightBasis),
    partBag: mode === 'from_kg' ? { mode, minKg: m.partBagMinKg ?? undefined } : { mode },
    standardUpdateAt: m.standardUpdateAvailable ? (m.standardPublishedAt ?? '') : null, mandiActive: m.mandiActive,
  }
}

const chargeBody = (i: ChargeInput) => ({
  appliesTo: i.appliesTo.toUpperCase(), cropId: i.cropId, nameEn: i.nameEn.trim(), nameHi: orNull(i.nameHi),
  basis: i.basis.toUpperCase(), rate: decimal(i.rate), treatment: i.treatment.toUpperCase(),
  expenseCategoryId: i.treatment === 'firm_pays' ? i.expenseCategoryId : null, autoApply: i.autoApply, effectiveFrom: i.from,
})
const PATH: Record<RuleKind, string> = { charge: 'charges', weight: 'weight-rules', rounding: 'rounding-rules' }

const backend: Source = {
  list: async () => {
    const w = await apiGet<{ myRole: 'OWNER' | 'STAFF'; mandis: FirmMandiWire[]; available: { id: string; nameEn: string; nameHi: string | null; district: string | null; state: string | null }[] }>('/api/v1/firm-mandis')
    return {
      myRole: w.myRole === 'OWNER' ? 'owner' : 'staff', mandis: w.mandis.map(firmMandiFrom),
      available: w.available.map((m) => ({ id: m.id, name_en: m.nameEn, name_hi: m.nameHi, district: m.district ?? '', state: m.state ?? '' })),
    }
  },
  add: async (_f, mandiId) => firmMandiFrom(await apiSend<FirmMandiWire>('POST', '/api/v1/firm-mandis', { mandiId })),
  setDefault: async (_f, mandiId) => firmMandiFrom(await apiSend<FirmMandiWire>('PUT', `/api/v1/firm-mandis/${mandiId}/default`)),
  setOptions: async (_f, mandiId, i) => firmMandiFrom(await apiSend<FirmMandiWire>('PUT', `/api/v1/firm-mandis/${mandiId}/options`, {
    amountWeightBasis: i.amountWeightBasis.toUpperCase(), partBagMode: i.partBag.mode.toUpperCase(),
    partBagMinKg: i.partBag.mode === 'from_kg' ? decimal(i.partBag.minKg ?? '') : null,
  })),
  rules: async (_f, mandiId) => rulesFrom(await apiGet<RulesWire>(`/api/v1/firm-mandis/${mandiId}/rules`)),
  saveCharge: async (_f, mandiId, ruleId, i) => rulesFrom(ruleId
    ? await apiSend<RulesWire>('PUT', `/api/v1/firm-mandis/${mandiId}/charges/${ruleId}`, chargeBody(i))
    : await apiSend<RulesWire>('POST', `/api/v1/firm-mandis/${mandiId}/charges`, chargeBody(i))),
  saveWeightRule: async (_f, mandiId, ruleId, i) => {
    const body = { cropId: i.cropId, basis: i.basis.toUpperCase(), value: decimal(i.value), effectiveFrom: i.from }
    return rulesFrom(ruleId
      ? await apiSend<RulesWire>('PUT', `/api/v1/firm-mandis/${mandiId}/weight-rules/${ruleId}`, body)
      : await apiSend<RulesWire>('POST', `/api/v1/firm-mandis/${mandiId}/weight-rules`, body))
  },
  saveRoundingRule: async (_f, mandiId, ruleId, i) => {
    const body = { target: i.target.toUpperCase(), precision: decimal(i.precision), mode: i.mode.toUpperCase(), effectiveFrom: i.from }
    return rulesFrom(ruleId
      ? await apiSend<RulesWire>('PUT', `/api/v1/firm-mandis/${mandiId}/rounding-rules/${ruleId}`, body)
      : await apiSend<RulesWire>('POST', `/api/v1/firm-mandis/${mandiId}/rounding-rules`, body))
  },
  endRule: async (_f, mandiId, kind, ruleId, from) =>
    rulesFrom(await apiSend<RulesWire>('POST', `/api/v1/firm-mandis/${mandiId}/${PATH[kind]}/${ruleId}/end`, { from })),
  setBagWeight: async (_f, mandiId, cropId, kg, from) => rulesFrom(await apiSend<RulesWire>('PUT',
    `/api/v1/firm-mandis/${mandiId}/bag-weights/${cropId}`, { bagWeightKg: kg.trim() === '' ? null : decimal(kg), effectiveFrom: from })),
  standardUpdate: async (_f, mandiId) => {
    const w = await apiGet<{
      version: number; appliedVersion: number; publishedAt: string | null
      charges: ChangeWire<ChargeWire>[]; weightRules: ChangeWire<WeightWire>[]; roundingRules: ChangeWire<RoundingWire>[]; bagWeights: ChangeWire<BagWire>[]
    }>(`/api/v1/firm-mandis/${mandiId}/standard-update`)
    return {
      version: w.version, appliedVersion: w.appliedVersion, publishedAt: w.publishedAt,
      charges: w.charges.map((c) => change(c, chargeFrom)), weightRules: w.weightRules.map((c) => change(c, weightFrom)),
      roundingRules: w.roundingRules.map((c) => change(c, roundingFrom)), bagWeights: w.bagWeights.map((c) => change(c, bagFrom)),
    }
  },
  applyStandardUpdate: async (_f, mandiId, from) =>
    rulesFrom(await apiSend<RulesWire>('POST', `/api/v1/firm-mandis/${mandiId}/standard-update`, { effectiveFrom: from })),
}

// ====================================================================== demo

type DemoMandi = FirmMandi & { rules: Omit<MandiRules, 'myRole' | 'today' | 'lockDate' | 'expenseCategories' | 'mandiId'>; pendingUpdate: Change<ChargeRule>[] }
const demoStore = new Map<string, DemoMandi[]>()
const DEMO_PLACES: Record<string, { city: string; district: string; state: string }> = {
  m1: { city: 'Khanna', district: 'Ludhiana', state: 'Punjab' },
  m2: { city: 'Rajpura', district: 'Patiala', state: 'Punjab' },
}
const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const invalid = (field: string, message: string) => new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', [{ field, code: 'INVALID_FORMAT', message }], null)
const cropRef = (id: string | null): CropRef | null => {
  const c = id ? demoCropList.find((x) => x.id === id) : undefined
  return c ? { id: c.id, name_en: c.name_en, name_hi: c.name_hi ?? null } : null
}
const demoCategories = (): ExpenseCategoryOption[] =>
  EXPENSE_CATEGORIES.map((k) => ({ id: `cat-${k}`, name_en: k, name_hi: null, systemKey: k, isActive: true }))
let demoSeq = 0
const demoId = (prefix: string) => `${prefix}${Date.now().toString(36)}${(demoSeq++).toString(36)}`

function seedRules(mandiId: string): DemoMandi['rules'] {
  if (mandiId !== 'm1') return { charges: [], weightRules: [], roundingRules: [], bagWeights: [] }
  return {
    charges: chargeVersions.map((r, i) => ({
      id: r.id, from: r.from, to: r.to, isActive: true, fromStandard: true, appliesTo: r.appliesTo, crop: cropRef(r.crop),
      nameEn: r.nameEn, nameHi: r.nameHi ?? null, basis: r.basis, rate: r.rate, treatment: r.treatment,
      expenseCategoryId: r.expenseCategory ? `cat-${r.expenseCategory}` : null, autoApply: r.autoApply, sortOrder: i + 1,
    })),
    weightRules: demoWeightRules.map((w) => ({
      id: w.id, from: w.from, to: w.to, isActive: true, fromStandard: true, crop: cropRef(w.crop),
      basis: w.basis === 'percent' ? 'percent_of_gross' : w.basis, value: w.value,
    })),
    roundingRules: [],
    bagWeights: demoBagWeights.filter((b) => b.source === 'mandi_crop').map((b) => ({
      id: `bw-${b.cropId}`, from: '2026-11-01', to: null, isActive: true, fromStandard: true, crop: cropRef(b.cropId)!, kg: b.kg,
    })),
  }
}

function demoMandis(firmId: string): DemoMandi[] {
  let list = demoStore.get(firmId)
  if (!list) {
    list = demoFirmMandis.map((m) => {
      const named = demoMandiList.find((x) => x.id === m.mandiId)!
      const rules = seedRules(m.mandiId)
      // The sample update for Khanna: mandi fee 1% → 1.25%, loading ₹3 → ₹3.50 per qtl.
      const pendingUpdate: Change<ChargeRule>[] = m.standardUpdate
        ? rules.charges.filter((r) => r.to === null && (r.nameEn === 'Mandi fee' || r.nameEn === 'Loading'))
          .map((r) => ({ current: r, standard: { ...r, id: '', from: '', rate: r.nameEn === 'Mandi fee' ? '1.25' : '3.5' } }))
        : []
      return {
        id: m.mandiId, name_en: named.name_en, name_hi: named.name_hi ?? null, ...(DEMO_PLACES[m.mandiId] ?? { city: '', district: m.district, state: m.state }),
        isDefault: m.isDefault, addedOn: m.addedOn, amountWeightBasis: 'net_weight', partBag: m.partBag,
        standardUpdateAt: m.standardUpdate ? m.standardUpdate.publishedOn : null, mandiActive: true, rules, pendingUpdate,
      }
    })
    demoStore.set(firmId, list)
  }
  return list
}

/** For the firm settings demo: the firm's mandis, default first. */
export function demoMandiOptions(firmId: string): { id: string; name_en: string; name_hi: string | null; isDefault: boolean }[] {
  return [...demoMandis(firmId)].sort((a, b) => Number(b.isDefault) - Number(a.isDefault))
    .map((m) => ({ id: m.id, name_en: m.name_en, name_hi: m.name_hi, isDefault: m.isDefault }))
}

export function demoSetDefaultMandi(firmId: string, mandiId: string) {
  const list = demoMandis(firmId)
  if (!list.some((m) => m.id === mandiId)) throw refuse(404, 'MANDI_NOT_FOUND', 'This mandi is not available.')
  list.forEach((m) => { m.isDefault = m.id === mandiId })
}

function demoFind(firmId: string, mandiId: string): DemoMandi {
  const m = demoMandis(firmId).find((x) => x.id === mandiId)
  if (!m) throw refuse(404, 'MANDI_NOT_FOUND', 'This mandi is not available.')
  return m
}

function demoOwner() {
  if (currentUser.role !== 'owner') throw refuse(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.')
}

const demoLockDate = (firmId: string) => demoFirms.find((f) => f.id === firmId)?.lockDate ?? null

function demoOpenDate(firmId: string, date: string): string {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) throw invalid('effectiveFrom', 'Choose the date.')
  const lock = demoLockDate(firmId)
  if (lock && date <= lock) throw refuse(409, 'RULE_DATE_LOCKED', 'The books are locked up to this date. Choose a date after the lock date.')
  return date
}

/**
 * The rule's successor starts on `from`: close it the day before, or replace it on its own start date.
 * `stopping` also takes a rule a later change has closed, as long as it is still in force on `from`.
 */
function demoEnd(rule: Dated, from: string, stopping = false) {
  if (!rule.isActive || rule.to !== null && !(stopping && from <= rule.to)) throw refuse(409, 'RULE_ENDED', 'This rule has already ended. Change the rule that follows it instead.')
  if (from < rule.from) throw refuse(409, 'RULE_DATE_BEFORE_START', 'This date is before the current rule starts. Choose its start date or a later date.')
  if (from === rule.from) rule.isActive = false
  else rule.to = dayBefore(from)
}

function demoRules(firmId: string, m: DemoMandi): MandiRules {
  return {
    myRole: currentUser.role, mandiId: m.id, today: TODAY, lockDate: demoLockDate(firmId), expenseCategories: demoCategories(),
    charges: [...m.rules.charges], weightRules: [...m.rules.weightRules], roundingRules: [...m.rules.roundingRules], bagWeights: [...m.rules.bagWeights],
  }
}

function demoDecimal(field: string, typed: string, { max, places, positive }: { max: number; places: number; positive: boolean }): string {
  const v = typed.trim()
  const ok = new RegExp(`^\\d+(\\.\\d{1,${places}})?$`).test(v) && (positive ? Number(v) > 0 : Number(v) >= 0) && Number(v) <= max
  if (!ok) throw invalid(field, 'Enter a valid number.')
  return new Decimal(v).toString()
}

function findRule<T extends Dated>(list: T[], id: string): T {
  const r = list.find((x) => x.id === id)
  if (!r) throw refuse(404, 'RULE_NOT_FOUND', 'Rule not found.')
  return r
}

const demo: Source = {
  list: async (firmId) => {
    const list = demoMandis(firmId)
    const mine = [...list].sort((a, b) => Number(b.isDefault) - Number(a.isDefault) || a.name_en.localeCompare(b.name_en))
    return {
      myRole: currentUser.role,
      mandis: mine.map(({ rules: _r, pendingUpdate: _p, ...m }) => m),
      available: demoMandiList.filter((x) => !list.some((m) => m.id === x.id))
        .map((x) => ({ id: x.id, name_en: x.name_en, name_hi: x.name_hi ?? null, district: '', state: 'Punjab' })),
    }
  },
  add: async (firmId, mandiId) => {
    demoOwner()
    const named = demoMandiList.find((x) => x.id === mandiId)
    if (!named) throw refuse(404, 'MANDI_NOT_FOUND', 'This mandi is not available.')
    if (demoMandis(firmId).some((m) => m.id === mandiId)) throw refuse(409, 'MANDI_ALREADY_ADDED', 'This mandi is already added to the firm.')
    const m: DemoMandi = {
      id: mandiId, name_en: named.name_en, name_hi: named.name_hi ?? null, ...(DEMO_PLACES[mandiId] ?? { city: '', district: '', state: '' }),
      isDefault: false, addedOn: TODAY, amountWeightBasis: 'net_weight', partBag: { mode: 'never' }, standardUpdateAt: null,
      mandiActive: true, rules: seedRules(mandiId), pendingUpdate: [],
    }
    demoMandis(firmId).push(m)
    return m
  },
  setDefault: async (firmId, mandiId) => {
    demoOwner()
    demoSetDefaultMandi(firmId, mandiId)
    return demoFind(firmId, mandiId)
  },
  setOptions: async (firmId, mandiId, i) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    m.amountWeightBasis = i.amountWeightBasis
    m.partBag = i.partBag.mode === 'from_kg'
      ? { mode: 'from_kg', minKg: demoDecimal('partBagMinKg', i.partBag.minKg ?? '', { max: 1000, places: 3, positive: true }) }
      : { mode: i.partBag.mode }
    return m
  },
  rules: async (firmId, mandiId) => demoRules(firmId, demoFind(firmId, mandiId)),
  saveCharge: async (firmId, mandiId, ruleId, i) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    const from = demoOpenDate(firmId, i.from)
    if (i.nameEn.trim() === '') throw invalid('nameEn', 'Enter the charge name.')
    const rate = demoDecimal('rate', i.rate, { max: i.basis === 'percent' ? 100 : 9_999_999_999, places: 4, positive: false })
    if (i.treatment === 'firm_pays' && !i.expenseCategoryId) throw invalid('expenseCategoryId', 'Choose the expense category for a charge the firm pays.')
    const old = ruleId ? findRule(m.rules.charges, ruleId) : null
    if (old) demoEnd(old, from)
    m.rules.charges.push({
      id: demoId('r'), from, to: null, isActive: true, fromStandard: old?.fromStandard ?? false,
      appliesTo: old?.appliesTo ?? i.appliesTo, crop: cropRef(i.cropId), nameEn: i.nameEn.trim().replace(/\s+/g, ' '), nameHi: orNull(i.nameHi),
      basis: i.basis, rate, treatment: i.treatment, expenseCategoryId: i.treatment === 'firm_pays' ? i.expenseCategoryId : null,
      autoApply: i.autoApply, sortOrder: old?.sortOrder ?? m.rules.charges.length + 1,
    })
    return demoRules(firmId, m)
  },
  saveWeightRule: async (firmId, mandiId, ruleId, i) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    const from = demoOpenDate(firmId, i.from)
    const value = demoDecimal('value', i.value, { max: i.basis === 'percent_of_gross' ? 100 : 99_999_999, places: 4, positive: false })
    const old = ruleId ? findRule(m.rules.weightRules, ruleId) : null
    if (old) demoEnd(old, from)
    m.rules.weightRules.push({ id: demoId('w'), from, to: null, isActive: true, fromStandard: old?.fromStandard ?? false, crop: cropRef(i.cropId), basis: i.basis, value })
    return demoRules(firmId, m)
  },
  saveRoundingRule: async (firmId, mandiId, ruleId, i) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    const from = demoOpenDate(firmId, i.from)
    const precision = demoDecimal('precision', i.precision, { max: 99_999_999, places: 4, positive: true })
    const old = ruleId ? findRule(m.rules.roundingRules, ruleId) : null
    const target = old?.target ?? i.target
    if (!old && m.rules.roundingRules.some((r) => r.target === target && r.isActive && (r.to === null || r.to >= from))) {
      throw refuse(409, 'RULE_OVERLAP', 'Another rule already covers these dates. Change that rule instead.')
    }
    if (old) demoEnd(old, from)
    m.rules.roundingRules.push({ id: demoId('rr'), from, to: null, isActive: true, fromStandard: old?.fromStandard ?? false, target, precision, mode: i.mode })
    return demoRules(firmId, m)
  },
  endRule: async (firmId, mandiId, kind, ruleId, from) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    const date = demoOpenDate(firmId, from)
    const list: Dated[] = kind === 'charge' ? m.rules.charges : kind === 'weight' ? m.rules.weightRules : m.rules.roundingRules
    demoEnd(findRule(list, ruleId), date, true)
    return demoRules(firmId, m)
  },
  setBagWeight: async (firmId, mandiId, cropId, kg, from) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    const date = demoOpenDate(firmId, from)
    const ref = cropRef(cropId)
    if (!ref) throw refuse(404, 'CROP_NOT_FOUND', 'Crop not found.')
    const weight = kg.trim() === '' ? null : demoDecimal('bagWeightKg', kg, { max: 1000, places: 3, positive: true })
    const open = m.rules.bagWeights.find((b) => b.crop.id === cropId && b.isActive && b.to === null)
    if (open && weight !== null && new Decimal(open.kg).eq(weight)) return demoRules(firmId, m)
    if (open) demoEnd(open, date)
    if (weight !== null) m.rules.bagWeights.push({ id: demoId('bw'), from: date, to: null, isActive: true, fromStandard: false, crop: ref, kg: weight })
    return demoRules(firmId, m)
  },
  standardUpdate: async (firmId, mandiId) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    return { version: 2, appliedVersion: 1, publishedAt: m.standardUpdateAt, charges: m.pendingUpdate, weightRules: [], roundingRules: [], bagWeights: [] }
  },
  applyStandardUpdate: async (firmId, mandiId, from) => {
    demoOwner()
    const m = demoFind(firmId, mandiId)
    if (m.standardUpdateAt === null) throw refuse(409, 'NO_STANDARD_UPDATE', 'There is no new standard update for this mandi.')
    const date = demoOpenDate(firmId, from)
    for (const c of m.pendingUpdate) {
      if (c.current) demoEnd(m.rules.charges.find((r) => r.id === c.current!.id)!, date)
      if (c.standard) m.rules.charges.push({ ...c.standard, id: demoId('r'), from: date, to: null, isActive: true, fromStandard: true })
    }
    m.pendingUpdate = []
    m.standardUpdateAt = null
    return demoRules(firmId, m)
  },
}

const source: Source = USE_BACKEND ? backend : demo
