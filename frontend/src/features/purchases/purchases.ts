import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { crops as sampleCrops, currentUser, TODAY, godowns as sampleGodowns, mandis as sampleMandis, purchaseSettings as sampleSettings,
  type DocumentStatus, type PaymentStatus, type StockStatus } from '@/mocks/data'
import { farmerPayments, findPurchase, purchases as samplePurchases, type Purchase as SamplePurchase } from '@/mocks/transactions'
import { allFarmers, findFarmer } from '@/mocks/farmerStore'
import type { ChargeLineInput, ChargeLineResult, ChargeRule, PurchasePreview, PurchaseSettings, RoundedValue } from './calculation/purchaseCalculation'

/**
 * Purchases of the active firm (PRD 9, 10, 19.2, 20), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/purchases. A draft is saved (POST, then PUT) and confirmed from what was saved
 *   (POST /{id}/confirm with the net payable the user saw: PURCHASE_TOTAL_CHANGED if the server's
 *   own calculation differs). The rules come from GET /purchases/settings for the mandi, crop and
 *   date, so the preview calculates with the same rules as the server.
 * - Demo: the sample purchases and settings; saving, confirming and cancelling change nothing.
 *
 * Every screen reads one shape, {@link PurchaseRecord}; its `preview` is the saved calculation in
 * the engine's own shape, so the bill prints from the snapshot, never from today's settings.
 */

export type NameRef = { id: string; name_en: string; name_hi: string | null }

export type PurchaseRecord = {
  id: string
  billNo: string | null
  date: string
  status: DocumentStatus
  stockStatus: StockStatus
  paymentStatus: PaymentStatus
  mandi: NameRef | null
  crop: NameRef | null
  farmer: { id: string; name: string; village: string; mobile: string } | null
  godown: { id: string; name: string } | null
  weightMode: 'bags' | 'actual'
  bagCount: string
  /** Typed on this purchase (not the default); '' when none. */
  bagWeightKg: string
  extraWeightKg: string
  actualWeightKg: string
  rate: string
  rateUnit: 'per_quintal' | 'per_kg'
  vehicleCount: string
  details: { variety: string; moisture: string; quality: string; lotRef: string; vehicleNo: string; weighmentRef: string; notes: string }
  preview: PurchasePreview
  netWeightKg: Decimal | null
  grossAmount: Decimal | null
  deductions: Decimal | null
  netPayable: Decimal | null
  paidAmount: Decimal
  /** Approved additional deductions linked to it (PRD 12.6): settled like a payment. */
  deductedAmount: Decimal
  outstanding: Decimal
  /** The charge changes as saved: a draft opens again as it was left. */
  choices: { addedRuleIds: string[]; oneOffs: ChargeRule[]; lines: ChargeLineInput[] }
  payments: { id: string; voucherNo: string; date: string; amount: Decimal }[]
  /** Stock received into godowns (PRD 11.2), oldest first, cancelled ones too. */
  receipts: StockReceipt[]
  /** Net weight still to be received (confirmed purchases; 0 otherwise). */
  pendingKg: Decimal
  expenses: { id: string; voucherNo: string; category: string; amount: Decimal; paid: boolean; cancelled: boolean }[]
  createdBy: string
  confirmedBy: string | null
  /** ISO instant */
  confirmedAt: string | null
  cancelReason: string | null
  /** A draft this user may change or delete (its creator, or an owner). */
  editable: boolean
}

export type StockReceipt = {
  id: string; date: string; godown: { id: string; name: string } | null; quantityKg: Decimal; bagCount: number | null
  notes: string; cancelled: boolean; cancelReason: string | null
}
export type ReceiveInput = { date: string; godownId: string; quantityKg: string; bagCount: string; notes: string }

export type PurchaseFilters = {
  from: string; to: string; mandi: string; crop: string; q: string; status: string; payment: string; stock: string
  /** One farmer's purchases (the farmer page). */
  farmer?: string
}
export type PurchasePage = { items: PurchaseRecord[]; total: number; page: number; size: number }

/** What the New Purchase form holds; numbers as typed. */
export type PurchaseForm = {
  date: string; mandiId: string; farmerId: string; cropId: string; godownId: string
  weightMode: 'bags' | 'actual'; bagCount: string; bagWeightKg: string; extraWeightKg: string; actualWeightKg: string
  rate: string; rateUnit: 'per_quintal' | 'per_kg'; vehicleCount: string
  variety: string; moisture: string; quality: string; lotRef: string; vehicleNo: string; weighmentRef: string; notes: string
}
/** The record-only details that may still change after confirming. */
export type PurchaseDetailsInput = Pick<PurchaseForm, 'variety' | 'quality' | 'lotRef' | 'vehicleNo' | 'weighmentRef' | 'notes'>
/** Is this Boli Parchi No. on another purchase of the mandi in that financial year? `exceptId`: the one being edited. */
export type ParchiCheck = { number: string; mandiId: string; date: string; exceptId: string | null }
export type SameParchi = { id: string; billNo: string | null; date: string; farmerName: string | null }
export type PurchaseChoices = PurchaseRecord['choices']
export type ConfirmInput = { expectedNetPayable: string; expenseAccountId: string | null }

const keys = {
  list: (firmId: string | undefined, f: PurchaseFilters, page: number) => ['purchases', firmId, 'list', f, page] as const,
  one: (firmId: string | undefined, id: string | undefined) => ['purchases', firmId, 'one', id] as const,
  settings: (firmId: string | undefined, mandiId: string, cropId: string, date: string) => ['purchase-settings', firmId, mandiId, cropId, date] as const,
  parchi: (firmId: string | undefined, c: ParchiCheck) => ['purchases', firmId, 'same-parchi', c] as const,
}

export const PAGE_SIZE = 25

/** Today's business date in India (the firm's time zone), yyyy-mm-dd; the sample date in the demo. */
export const businessToday = () => (USE_BACKEND ? new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' }) : TODAY)

export function usePurchases(firmId: string | undefined, filters: PurchaseFilters, page: number) {
  return useQuery({
    queryKey: keys.list(firmId, filters, page),
    queryFn: () => loadPurchases(filters, page),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

export function usePurchase(firmId: string | undefined, id: string | undefined) {
  return useQuery({ queryKey: keys.one(firmId, id), queryFn: () => source.get(id!), enabled: firmId !== undefined && id !== undefined })
}

/** The rules in force for this mandi, crop and date; kept while the next ones load. */
export function usePurchaseSettings(firmId: string | undefined, mandiId: string, cropId: string, date: string) {
  return useQuery({
    queryKey: keys.settings(firmId, mandiId, cropId, date),
    queryFn: () => source.settings(mandiId, cropId, date),
    enabled: firmId !== undefined && mandiId !== '' && /^\d{4}-\d{2}-\d{2}$/.test(date),
    placeholderData: (previous) => previous,
    staleTime: 60_000,
  })
}

export const loadPurchases = (filters: PurchaseFilters, page: PageNo) => source.list(filters, page)
export const findSameParchi = (check: ParchiCheck) => source.sameParchi(check)

/** Other purchases (not cancelled) with the same Boli Parchi No.; asks nothing until there is a number. */
export function useSameParchi(firmId: string | undefined, check: ParchiCheck) {
  return useQuery({
    queryKey: keys.parchi(firmId, check),
    queryFn: () => findSameParchi(check),
    enabled: firmId !== undefined && check.number.trim() !== '' && check.mandiId !== '' && /^\d{4}-\d{2}-\d{2}$/.test(check.date),
  })
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await queryClient.invalidateQueries({ queryKey: ['purchases', firmId] })
  return value
}

export const purchasesApi = {
  /**
   * Create (id null) or change a draft. Creating, confirming, cancelling and receiving take an
   * idempotency key (`newActionKey()`), made once per user action and sent again on a retry.
   */
  save: (firmId: string, id: string | null, form: PurchaseForm, choices: PurchaseChoices, key: string) =>
    changed(firmId, source.save(id, form, choices, key)),
  confirm: (firmId: string, id: string, input: ConfirmInput, key: string) => changed(firmId, source.confirm(id, input, key)),
  cancel: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancel(id, reason, key)),
  remove: (firmId: string, id: string) => changed(firmId, source.remove(id)),
  /** The details that change no amount, on a confirmed purchase. The stock and payment lists show the parchi number. */
  details: async (firmId: string, id: string, input: PurchaseDetailsInput) => {
    const saved = await changed(firmId, source.details(id, input))
    await Promise.all(['farmer-payments', 'stock'].map((k) => queryClient.invalidateQueries({ queryKey: [k, firmId] })))
    return saved
  },
  /** PRD 11.2: grain of a confirmed purchase arriving in a godown, in full or in part. */
  receive: (firmId: string, id: string, input: ReceiveInput, key: string) => changed(firmId, source.receive(id, input, key)),
  /** Owner only, with a reason: the receipt's stock goes back out. */
  cancelReceipt: (firmId: string, id: string, receiptId: string, reason: string, key: string) =>
    changed(firmId, source.cancelReceipt(id, receiptId, reason, key)),
  /** PRD 10.3: every print and reprint is logged. */
  printed: (id: string, language: 'en' | 'hi', format: 'a4' | 'receipt') => source.printed(id, language, format),
}

type Source = {
  list(f: PurchaseFilters, page: PageNo): Promise<PurchasePage>
  get(id: string): Promise<PurchaseRecord>
  settings(mandiId: string, cropId: string, date: string): Promise<PurchaseSettings>
  save(id: string | null, form: PurchaseForm, choices: PurchaseChoices, key: string): Promise<PurchaseRecord>
  confirm(id: string, input: ConfirmInput, key: string): Promise<PurchaseRecord>
  cancel(id: string, reason: string, key: string): Promise<PurchaseRecord>
  remove(id: string): Promise<void>
  details(id: string, input: PurchaseDetailsInput): Promise<PurchaseRecord>
  sameParchi(check: ParchiCheck): Promise<SameParchi[]>
  receive(id: string, input: ReceiveInput, key: string): Promise<PurchaseRecord>
  cancelReceipt(id: string, receiptId: string, reason: string, key: string): Promise<PurchaseRecord>
  printed(id: string, language: 'en' | 'hi', format: 'a4' | 'receipt'): Promise<void>
}

const blank = (v: string | null | undefined) => (v === null || v === undefined ? '' : v)
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())
const dec = (v: string | null | undefined) => (v === null || v === undefined ? null : new Decimal(v))
const lower = <T extends string>(v: string) => v.toLowerCase() as T

// ====================================================================== backend

type Ref = { id: string; nameEn: string; nameHi: string | null }
type Rounded = { unrounded: string; value: string } | null
type LineWire = {
  key: string; ruleId: string | null; nameEn: string; nameHi: string | null; basis: string; rate: string; treatment: string
  expenseCategoryId: string | null; autoApply: boolean; oneOff: boolean; base: string | null; calculatedUnrounded: string
  calculated: string; removed: boolean; overridden: boolean; overrideAmount: string | null; overrideReason: string | null
  finalAmount: string; includesPartBag: boolean
}
type PurchaseWire = {
  id: string; purchaseNo: string | null; purchaseDate: string; status: string; stockStatus: string; paymentStatus: string
  mandi: Ref | null; farmer: { id: string; name: string; villageCity: string | null; mobile: string | null } | null; crop: Ref | null
  godown: { id: string; name: string } | null; variety: string | null; moisturePercent: string | null; qualityNote: string | null
  lotRef: string | null; vehicleNo: string | null; vehicleCount: number; weighmentRef: string | null; notes: string | null
  weightMode: string; bagCount: number | null; bagWeightKg: string | null; bagWeightSource: string | null
  extraWeightKg: string | null; actualWeightKg: string | null; grossWeightKg: Rounded; weightDeductionKg: Rounded
  netWeightKg: Rounded; amountWeightKg: string | null; rate: string | null; rateUnit: string | null; grossAmount: Rounded
  farmerDeductionsTotal: string | null; firmChargesTotal: string | null; netPayable: Rounded; partBagCounted: boolean
  chargeBagCount: string | null; lines: LineWire[]
  choices: {
    addedRuleIds: string[]
    oneOffs: { key: string; nameEn: string; nameHi: string | null; amount: string; treatment: string; expenseCategoryId: string | null }[]
    lines: { ruleId: string; removed: boolean; overrideAmount: string | null; overrideReason: string | null }[]
  }
  paidAmount: string; deductedAmount?: string; outstanding: string | null
  allocations: { paymentId: string; voucherNo: string; paymentDate: string; amount: string; status: string }[]
  receipts: { id: string; receiptDate: string; godown: { id: string; name: string } | null; quantityKg: string
    bagCount: number | null; notes: string | null; status: string; cancelReason: string | null }[]
  expenses: { id: string; voucherNo: string; categoryNameEn: string | null; amount: string; paymentStatus: string; status: string }[]
  createdByName: string | null; confirmedByName: string | null; confirmedAt: string | null; cancelReason: string | null
  editable: boolean
}
export type SettingsWire = {
  bagWeightDefault: { value: string; source: string } | null
  weightDeductions: { basis: string; value: string }[]
  amountWeightBasis: string
  charges: { id: string; nameEn: string; nameHi: string | null; basis: string; rate: string; treatment: string; autoApply: boolean; expenseCategoryId: string | null }[]
  rounding: { target: string; precision: string; mode: string }[]
  partBag: { mode: string; minKg: string | null }
}

const ref = (r: Ref | null): NameRef | null => (r ? { id: r.id, name_en: r.nameEn, name_hi: r.nameHi } : null)
const rounded = (r: Rounded): RoundedValue | null => {
  if (!r) return null
  const unrounded = new Decimal(r.unrounded)
  const value = new Decimal(r.value)
  return { unrounded, value, rounded: !unrounded.equals(value) }
}

function line(l: LineWire): ChargeLineResult {
  return {
    rule: { id: l.key, nameEn: l.nameEn, nameHi: l.nameHi ?? undefined, basis: lower(l.basis), rate: l.rate, treatment: lower(l.treatment),
      autoApply: l.autoApply, expenseCategory: l.expenseCategoryId ?? undefined, oneOff: l.oneOff || undefined },
    base: dec(l.base),
    calculated: rounded({ unrounded: l.calculatedUnrounded, value: l.calculated })!,
    removed: l.removed,
    overridden: l.overridden,
    overrideReason: l.overrideReason ?? undefined,
    final: new Decimal(l.finalAmount),
    includesPartBag: l.includesPartBag || undefined,
  }
}

function fromWire(w: PurchaseWire): PurchaseRecord {
  const typedBagWeight = w.bagWeightSource === 'TRANSACTION' || w.bagWeightSource === 'MANUAL'
  const lines = w.lines.map(line)
  const preview: PurchasePreview = {
    missing: [],
    bagWeight: w.bagWeightKg && w.bagWeightSource ? { value: new Decimal(w.bagWeightKg), source: lower(w.bagWeightSource) } : null,
    bagCount: w.bagCount === null ? null : new Decimal(w.bagCount),
    extraWeight: dec(w.extraWeightKg),
    partBagCounted: w.partBagCounted,
    chargeBagCount: dec(w.chargeBagCount),
    grossWeight: rounded(w.grossWeightKg),
    weightDeduction: rounded(w.weightDeductionKg),
    netWeight: rounded(w.netWeightKg),
    amountWeight: dec(w.amountWeightKg),
    grossAmount: rounded(w.grossAmount),
    farmerLines: lines.filter((l) => l.rule.treatment !== 'firm_pays'),
    firmLines: lines.filter((l) => l.rule.treatment === 'firm_pays'),
    farmerDeductionsTotal: new Decimal(w.farmerDeductionsTotal ?? 0),
    firmChargesTotal: new Decimal(w.firmChargesTotal ?? 0),
    netPayable: rounded(w.netPayable),
  }
  const paid = new Decimal(w.paidAmount)
  const receipts: StockReceipt[] = w.receipts.map((r) => ({ id: r.id, date: r.receiptDate, godown: r.godown,
    quantityKg: new Decimal(r.quantityKg), bagCount: r.bagCount, notes: blank(r.notes), cancelled: r.status === 'CANCELLED',
    cancelReason: r.cancelReason }))
  const receivedKg = receipts.filter((r) => !r.cancelled).reduce((sum, r) => sum.plus(r.quantityKg), new Decimal(0))
  return {
    id: w.id, billNo: w.purchaseNo, date: w.purchaseDate, status: lower(w.status), stockStatus: lower(w.stockStatus),
    paymentStatus: lower(w.paymentStatus), mandi: ref(w.mandi), crop: ref(w.crop),
    farmer: w.farmer ? { id: w.farmer.id, name: w.farmer.name, village: blank(w.farmer.villageCity), mobile: blank(w.farmer.mobile) } : null,
    godown: w.godown, weightMode: lower(w.weightMode), bagCount: w.bagCount === null ? '' : String(w.bagCount),
    bagWeightKg: typedBagWeight ? blank(w.bagWeightKg) : '', extraWeightKg: w.weightMode === 'BAGS' ? blank(w.extraWeightKg) : '',
    actualWeightKg: blank(w.actualWeightKg), rate: blank(w.rate), rateUnit: w.rateUnit === 'PER_KG' ? 'per_kg' : 'per_quintal',
    vehicleCount: String(w.vehicleCount),
    details: { variety: blank(w.variety), moisture: blank(w.moisturePercent), quality: blank(w.qualityNote), lotRef: blank(w.lotRef),
      vehicleNo: blank(w.vehicleNo), weighmentRef: blank(w.weighmentRef), notes: blank(w.notes) },
    preview,
    netWeightKg: preview.netWeight?.value ?? null,
    grossAmount: preview.grossAmount?.value ?? null,
    deductions: w.farmerDeductionsTotal === null ? null : new Decimal(w.farmerDeductionsTotal),
    netPayable: preview.netPayable?.value ?? null,
    paidAmount: paid,
    deductedAmount: new Decimal(w.deductedAmount ?? 0),
    outstanding: w.outstanding === null ? new Decimal(0) : new Decimal(w.outstanding),
    choices: {
      addedRuleIds: w.choices.addedRuleIds,
      oneOffs: w.choices.oneOffs.map((o) => ({ id: o.key, nameEn: o.nameEn, nameHi: o.nameHi ?? undefined, basis: 'fixed' as const,
        rate: o.amount, treatment: lower(o.treatment), autoApply: true, oneOff: true, expenseCategory: o.expenseCategoryId ?? undefined })),
      lines: w.choices.lines.map((l) => ({ ruleId: l.ruleId, removed: l.removed || undefined,
        overrideAmount: l.overrideAmount ?? undefined, overrideReason: l.overrideReason ?? undefined })),
    },
    payments: w.allocations.filter((a) => a.status === 'ACTIVE')
      .map((a) => ({ id: a.paymentId, voucherNo: a.voucherNo, date: a.paymentDate, amount: new Decimal(a.amount) })),
    receipts,
    pendingKg: w.status === 'CONFIRMED' && preview.netWeight ? Decimal.max(0, preview.netWeight.value.minus(receivedKg)) : new Decimal(0),
    expenses: w.expenses.map((e) => ({ id: e.id, voucherNo: e.voucherNo, category: blank(e.categoryNameEn), amount: new Decimal(e.amount),
      paid: e.paymentStatus === 'PAID', cancelled: e.status === 'CANCELLED' })),
    createdBy: blank(w.createdByName), confirmedBy: w.confirmedByName, confirmedAt: w.confirmedAt, cancelReason: w.cancelReason,
    editable: w.editable,
  }
}

export function settingsFromWire(w: SettingsWire): PurchaseSettings {
  return {
    bagWeightDefault: w.bagWeightDefault ? { value: w.bagWeightDefault.value, source: lower(w.bagWeightDefault.source) } : null,
    weightDeductions: w.weightDeductions.map((d) => ({ basis: lower(d.basis), value: d.value })),
    amountWeightBasis: lower(w.amountWeightBasis),
    charges: w.charges.map((c) => ({ id: c.id, nameEn: c.nameEn, nameHi: c.nameHi ?? undefined, basis: lower(c.basis), rate: c.rate,
      treatment: lower(c.treatment), autoApply: c.autoApply, expenseCategory: c.expenseCategoryId ?? undefined })),
    rounding: Object.fromEntries(w.rounding.map((r) => [r.target.toLowerCase(), { precision: r.precision, mode: lower(r.mode) }])),
    partBag: { mode: lower(w.partBag.mode), minKg: w.partBag.minKg ?? undefined },
  }
}

const whole = (v: string) => (orNull(v) === null ? null : Number(v.trim()))

function toWire(f: PurchaseForm, c: PurchaseChoices) {
  return {
    purchaseDate: f.date, mandiId: f.mandiId, farmerId: orNull(f.farmerId), cropId: orNull(f.cropId), godownId: orNull(f.godownId),
    weightMode: f.weightMode.toUpperCase(), bagCount: whole(f.bagCount), bagWeightKg: orNull(f.bagWeightKg),
    extraWeightKg: f.weightMode === 'bags' ? orNull(f.extraWeightKg) : null, actualWeightKg: orNull(f.actualWeightKg),
    rate: orNull(f.rate), rateUnit: f.rateUnit.toUpperCase(), vehicleCount: whole(f.vehicleCount),
    addedRuleIds: c.addedRuleIds,
    oneOffs: c.oneOffs.map((o) => ({ key: o.id, nameEn: o.nameEn, nameHi: o.nameHi ?? null, amount: o.rate,
      treatment: o.treatment.toUpperCase(), expenseCategoryId: o.expenseCategory ?? null })),
    lines: c.lines.filter((l) => l.removed || l.overrideAmount !== undefined)
      .map((l) => ({ ruleId: l.ruleId, removed: Boolean(l.removed), overrideAmount: l.overrideAmount ?? null, overrideReason: l.overrideReason ?? null })),
    variety: orNull(f.variety), moisturePercent: orNull(f.moisture), qualityNote: orNull(f.quality), lotRef: orNull(f.lotRef),
    vehicleNo: orNull(f.vehicleNo), weighmentRef: orNull(f.weighmentRef), notes: orNull(f.notes),
  }
}

const query = (f: PurchaseFilters, page: PageNo) => {
  const p = pageParams(page, PAGE_SIZE)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.mandi) p.set('mandiId', f.mandi)
  if (f.crop) p.set('cropId', f.crop)
  if (f.q.trim()) p.set('q', f.q.trim())
  if (f.status) p.set('status', f.status.toUpperCase())
  if (f.payment) p.set('paymentStatus', f.payment.toUpperCase())
  if (f.stock) p.set('stockStatus', f.stock.toUpperCase())
  if (f.farmer) p.set('farmerId', f.farmer)
  return p.toString()
}

const listItem = (w: {
  id: string; purchaseNo: string | null; lotRef: string | null; purchaseDate: string; status: string; paymentStatus: string; stockStatus: string
  mandi: Ref | null; farmer: PurchaseWire['farmer']; crop: Ref | null; netWeightKg: string | null; rate: string | null
  rateUnit: string | null; grossAmount: string | null; farmerDeductionsTotal: string | null; netPayable: string | null
  outstanding: string | null; editable: boolean
  variety: string | null; bagCount: number | null; grossWeightKg: string | null; weightDeductionKg: string | null
}): PurchaseRecord => fromWire({
  ...w, godown: null, moisturePercent: null, qualityNote: null, vehicleNo: null, vehicleCount: 1,
  weighmentRef: null, notes: null, weightMode: 'BAGS', bagWeightKg: null, bagWeightSource: null, extraWeightKg: null,
  actualWeightKg: null, grossWeightKg: w.grossWeightKg === null ? null : { unrounded: w.grossWeightKg, value: w.grossWeightKg },
  weightDeductionKg: w.weightDeductionKg === null ? null : { unrounded: w.weightDeductionKg, value: w.weightDeductionKg },
  netWeightKg: w.netWeightKg === null ? null : { unrounded: w.netWeightKg, value: w.netWeightKg }, amountWeightKg: null,
  grossAmount: w.grossAmount === null ? null : { unrounded: w.grossAmount, value: w.grossAmount }, firmChargesTotal: null,
  netPayable: w.netPayable === null ? null : { unrounded: w.netPayable, value: w.netPayable }, partBagCounted: false,
  chargeBagCount: null, lines: [], choices: { addedRuleIds: [], oneOffs: [], lines: [] }, paidAmount: '0', allocations: [], receipts: [],
  expenses: [], createdByName: null, confirmedByName: null, confirmedAt: null, cancelReason: null,
})

const backend: Source = {
  list: async (f, page) => {
    const r = await apiGet<{ items: Parameters<typeof listItem>[0][]; total: number; page: number; size: number }>(`/api/v1/purchases?${query(f, page)}`)
    return { items: r.items.map(listItem), total: r.total, page: r.page, size: r.size }
  },
  get: async (id) => fromWire(await apiGet<PurchaseWire>(`/api/v1/purchases/${id}`)),
  settings: async (mandiId, cropId, date) => {
    const p = new URLSearchParams({ mandiId, date })
    if (cropId) p.set('cropId', cropId)
    return settingsFromWire(await apiGet<SettingsWire>(`/api/v1/purchases/settings?${p}`))
  },
  save: async (id, form, choices, key) => fromWire(id === null
    ? await apiSend<PurchaseWire>('POST', '/api/v1/purchases', toWire(form, choices), { idempotencyKey: key })
    : await apiSend<PurchaseWire>('PUT', `/api/v1/purchases/${id}`, toWire(form, choices))),
  confirm: async (id, i, key) => fromWire(await apiSend<PurchaseWire>('POST', `/api/v1/purchases/${id}/confirm`,
    { expectedNetPayable: i.expectedNetPayable, expenseMoneyAccountId: i.expenseAccountId }, { idempotencyKey: key })),
  cancel: async (id, reason, key) =>
    fromWire(await apiSend<PurchaseWire>('POST', `/api/v1/purchases/${id}/cancel`, { reason }, { idempotencyKey: key })),
  remove: async (id) => { await apiSend<void>('DELETE', `/api/v1/purchases/${id}`) },
  details: async (id, i) => fromWire(await apiSend<PurchaseWire>('PUT', `/api/v1/purchases/${id}/details`, {
    variety: orNull(i.variety), qualityNote: orNull(i.quality), lotRef: orNull(i.lotRef), vehicleNo: orNull(i.vehicleNo),
    weighmentRef: orNull(i.weighmentRef), notes: orNull(i.notes),
  })),
  sameParchi: async (c) => {
    const p = new URLSearchParams({ mandiId: c.mandiId, number: c.number.trim(), date: c.date })
    if (c.exceptId) p.set('exceptId', c.exceptId)
    const w = await apiGet<{ purchases: { id: string; purchaseNo: string | null; purchaseDate: string; farmerName: string | null }[] }>(
      `/api/v1/purchases/same-parchi?${p}`)
    return w.purchases.map((x) => ({ id: x.id, billNo: x.purchaseNo, date: x.purchaseDate, farmerName: x.farmerName }))
  },
  receive: async (id, i, key) => fromWire(await apiSend<PurchaseWire>('POST', `/api/v1/purchases/${id}/receipts`, {
    receiptDate: i.date, godownId: i.godownId, quantityKg: i.quantityKg.trim(), bagCount: whole(i.bagCount), notes: orNull(i.notes),
  }, { idempotencyKey: key })),
  cancelReceipt: async (id, receiptId, reason, key) => fromWire(await apiSend<PurchaseWire>('POST',
    `/api/v1/purchases/${id}/receipts/${receiptId}/cancel`, { reason }, { idempotencyKey: key })),
  printed: async (id, language, format) => {
    await apiSend<void>('POST', `/api/v1/purchases/${id}/print`, { language: language.toUpperCase(), format: format.toUpperCase() })
  },
}

// ====================================================================== demo

function fromSample(p: SamplePurchase): PurchaseRecord {
  const mandi = sampleMandis.find((m) => m.id === p.mandiId)
  const crop = sampleCrops.find((c) => c.id === p.cropId)
  const farmer = findFarmer(p.farmerId)
  const godown = sampleGodowns.find((g) => g.id === p.godownId)
  const d = p.details ?? {}
  return {
    id: p.id, billNo: p.billNo, date: p.date, status: p.status, stockStatus: p.stockStatus, paymentStatus: p.paymentStatus,
    mandi: mandi ? { id: mandi.id, name_en: mandi.name_en, name_hi: mandi.name_hi ?? null } : null,
    crop: crop ? { id: crop.id, name_en: crop.name_en, name_hi: crop.name_hi ?? null } : null,
    farmer: farmer ? { id: farmer.id, name: farmer.name, village: farmer.village, mobile: farmer.mobile } : null,
    godown: godown ? { id: godown.id, name: godown.name_en } : null,
    weightMode: 'bags', bagCount: p.bagCount, bagWeightKg: '', extraWeightKg: p.extraWeightKg ?? '', actualWeightKg: '',
    rate: p.rate, rateUnit: p.rateUnit, vehicleCount: '1',
    details: { variety: d.variety ?? '', moisture: d.moisture ?? '', quality: d.quality ?? '', lotRef: d.lotRef ?? '',
      vehicleNo: d.vehicleNo ?? '', weighmentRef: d.weighmentRef ?? '', notes: '' },
    preview: p.preview, netWeightKg: p.netWeightKg, grossAmount: p.grossAmount, deductions: p.deductions, netPayable: p.netPayable,
    paidAmount: p.paidAmount, deductedAmount: new Decimal(0), outstanding: p.outstanding,
    choices: { addedRuleIds: [], oneOffs: [], lines: [] },
    payments: farmerPayments.filter((x) => x.allocations.some((a) => a.purchaseId === p.id))
      .map((x) => ({ id: x.id, voucherNo: x.voucherNo, date: x.date, amount: x.allocations.find((a) => a.purchaseId === p.id)!.amount })),
    expenses: [],
    receipts: p.status === 'confirmed' && p.stockStatus !== 'not_received' && godown
      ? [{ id: `${p.id}-r1`, date: p.date, godown: { id: godown.id, name: godown.name_en },
          quantityKg: p.stockStatus === 'received' ? p.netWeightKg : p.netWeightKg.div(2).toDecimalPlaces(3),
          bagCount: null, notes: '', cancelled: false, cancelReason: null }]
      : [],
    pendingKg: p.status !== 'confirmed' || p.stockStatus === 'received' ? new Decimal(0)
      : p.stockStatus === 'not_received' ? p.netWeightKg : p.netWeightKg.minus(p.netWeightKg.div(2).toDecimalPlaces(3)),
    createdBy: p.createdBy, confirmedBy: p.confirmedBy ?? null, confirmedAt: p.confirmedAt ?? null, cancelReason: p.cancelReason ?? null,
    editable: p.status === 'draft',
  }
}

const notFound = () => new ApiError(404, 'PURCHASE_NOT_FOUND', 'Purchase not found.', [], null)

/** The year the financial year of a yyyy-mm-dd date starts in (1 April). */
const financialYear = (date: string) => Number(date.slice(0, 4)) - (date.slice(5, 7) < '04' ? 1 : 0)

const demo: Source = {
  list: async (f, page) => {
    const q = f.q.trim().toLowerCase()
    const name = (id: string) => allFarmers().find((x) => x.id === id)?.name.toLowerCase() ?? ''
    const found = samplePurchases.filter((p) => (!f.from || p.date >= f.from) && (!f.to || p.date <= f.to)
      && (!f.mandi || p.mandiId === f.mandi) && (!f.crop || p.cropId === f.crop)
      && (!f.status || p.status === f.status) && (!f.payment || p.paymentStatus === f.payment)
      && (!f.stock || p.stockStatus === f.stock) && (!f.farmer || p.farmerId === f.farmer)
      && (!q || name(p.farmerId).includes(q) || (p.billNo ?? '').toLowerCase().includes(q)
        || (p.details?.lotRef ?? '').toLowerCase().includes(q)))
    return { items: pageOf(found, page, PAGE_SIZE).map(fromSample), total: found.length, page: page === 'all' ? 1 : page, size: PAGE_SIZE }
  },
  get: async (id) => {
    const p = findPurchase(id)
    if (!p) throw notFound()
    return fromSample(p)
  },
  settings: async () => sampleSettings,
  // Design preview: nothing is stored; the screen says so.
  save: async (id) => {
    const p = id ? findPurchase(id) : samplePurchases.find((x) => x.status === 'draft')
    if (!p) throw notFound()
    return fromSample(p)
  },
  confirm: async (id) => {
    const p = findPurchase(id) ?? samplePurchases.find((x) => x.status === 'confirmed')!
    return fromSample(p)
  },
  cancel: async (id) => {
    if (currentUser.role !== 'owner') throw new ApiError(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.', [], null)
    const p = findPurchase(id)
    if (!p) throw notFound()
    return fromSample(p)
  },
  remove: async () => {},
  details: async (id) => demo.get(id),
  sameParchi: async (c) => samplePurchases.filter((p) => p.status !== 'cancelled' && p.id !== c.exceptId && p.mandiId === c.mandiId
    && financialYear(p.date) === financialYear(c.date)
    && p.details?.lotRef?.trim().toLowerCase() === c.number.trim().toLowerCase()).slice(0, 3)
    .map((p) => ({ id: p.id, billNo: p.billNo, date: p.date, farmerName: findFarmer(p.farmerId)?.name ?? null })),
  receive: async (id) => demo.get(id),
  cancelReceipt: async (id) => demo.get(id),
  printed: async () => {},
}

const source: Source = USE_BACKEND ? backend : demo

/** Demo-only: is this screen showing sample data that is never saved? */
export const SAVES = USE_BACKEND
