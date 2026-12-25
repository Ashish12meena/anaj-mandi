import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { crops as sampleCrops, currentUser, godowns as sampleGodowns, mandis as sampleMandis, saleSettings as sampleSettings,
  type DocumentStatus, type PaymentStatus } from '@/mocks/data'
import { clientReceipts, findSale, sales as sampleSales, stockOf, type Sale as SampleSale } from '@/mocks/stock'
import { purchases as samplePurchases } from '@/mocks/transactions'
import { allClients, findClientById } from '@/mocks/clientStore'
import type { ChargeLineInput, ChargeLineResult, ChargeRule, RoundedValue } from '@/features/purchases/calculation/purchaseCalculation'
import type { NameRef } from '@/features/purchases/purchases'
import type { SalePreview, SaleSettings, SaleStock } from './calculation/saleCalculation'

/**
 * Sales of the active firm (PRD 14, 20), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/sales. A draft is saved (POST, then PUT) and confirmed from what was saved
 *   (POST /{id}/confirm with the net receivable the user saw: SALE_TOTAL_CHANGED if the server's
 *   own calculation differs). GET /sales/settings gives the mandi's sale charges and the godown +
 *   crop stock, so the preview works with the same figures as the server.
 * - Demo: the sample sales; saving, confirming and cancelling change nothing.
 *
 * Every screen reads one shape, {@link SaleRecord}; its `preview` is the saved calculation in the
 * engine's own shape, so the bill prints from the snapshot, never from today's settings.
 */

export type SaleRecord = {
  id: string
  saleNo: string | null
  date: string
  status: DocumentStatus
  paymentStatus: PaymentStatus
  client: { id: string; name: string; village: string; mobile: string } | null
  crop: NameRef | null
  godown: { id: string; name: string } | null
  mandi: NameRef | null
  bagCount: string
  /** As typed, in kg; '' when none. */
  quantityKg: string
  rate: string
  rateUnit: 'per_quintal' | 'per_kg'
  details: { vehicleNo: string; clientRef: string; notes: string }
  preview: SalePreview
  quantity: Decimal | null
  grossAmount: Decimal | null
  invoiceDeductions: Decimal | null
  netReceivable: Decimal | null
  /** Confirmed sales; a draft's is worked out on confirmation. */
  costOfGoods: Decimal | null
  margin: Decimal | null
  /** The holding the sale was costed against (confirmed) or last worked out with (draft). */
  stock: { availableKg: Decimal; avgCostPerKg: Decimal; value: Decimal } | null
  paidAmount: Decimal
  outstanding: Decimal
  /** The charge changes as saved: a draft opens again as it was left. */
  choices: { addedRuleIds: string[]; oneOffs: ChargeRule[]; lines: ChargeLineInput[] }
  /** Client receipts set against this sale. */
  receipts: { id: string; voucherNo: string; date: string; amount: Decimal }[]
  expenses: { id: string; voucherNo: string; category: string; amount: Decimal; paid: boolean; cancelled: boolean }[]
  createdBy: string
  confirmedBy: string | null
  /** ISO instant */
  confirmedAt: string | null
  cancelReason: string | null
  /** A draft this user may change or delete (its creator, or an owner). */
  editable: boolean
}

export type SaleFilters = {
  from: string; to: string; crop: string; godown: string; q: string; status: string; payment: string
  /** One client's sales (the client page). */
  client?: string
}
export type SalePage = { items: SaleRecord[]; total: number; page: number; size: number }

/** What the New Sale form holds; numbers as typed, the quantity in kg. */
export type SaleForm = {
  date: string; clientId: string; cropId: string; godownId: string; mandiId: string
  quantityKg: string; rate: string; rateUnit: 'per_quintal' | 'per_kg'; bagCount: string
  vehicleNo: string; clientRef: string; notes: string
}
export type SaleChoices = SaleRecord['choices']
export type ConfirmSaleInput = { expectedNetReceivable: string; expenseAccountId: string | null }

/** What a new sale works with: the charges in force, the godown + crop stock, and grain bought but not yet received. */
export type SaleContext = { settings: SaleSettings; stock: SaleStock | null; awaitingKg: Decimal | null }

const keys = {
  list: (firmId: string | undefined, f: SaleFilters, page: number) => ['sales', firmId, 'list', f, page] as const,
  one: (firmId: string | undefined, id: string | undefined) => ['sales', firmId, 'one', id] as const,
  settings: (firmId: string | undefined, mandiId: string, cropId: string, godownId: string, date: string) =>
    ['sales', firmId, 'settings', mandiId, cropId, godownId, date] as const,
}

export const PAGE_SIZE = 25

export function useSales(firmId: string | undefined, filters: SaleFilters, page: number) {
  return useQuery({
    queryKey: keys.list(firmId, filters, page),
    queryFn: () => source.list(filters, page),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

export function useSale(firmId: string | undefined, id: string | undefined) {
  return useQuery({ queryKey: keys.one(firmId, id), queryFn: () => source.get(id!), enabled: firmId !== undefined && id !== undefined })
}

/** The charges and stock for this mandi, crop, godown and date; kept while the next ones load. */
export function useSaleContext(firmId: string | undefined, mandiId: string, cropId: string, godownId: string, date: string) {
  return useQuery({
    queryKey: keys.settings(firmId, mandiId, cropId, godownId, date),
    queryFn: () => source.settings(mandiId, cropId, godownId, date),
    enabled: firmId !== undefined && /^\d{4}-\d{2}-\d{2}$/.test(date),
    placeholderData: (previous) => previous,
  })
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  // A sale changes the godown's stock and the client's balance as well as the sale register; confirming
  // one takes the client's advance and cancelling one frees what receipts had settled.
  await Promise.all(['sales', 'godowns', 'clients', 'client-receipts'].map((k) =>
    queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  return value
}

/** Every sale that matches, for a file. */
export const loadAllSales = async (filters: SaleFilters) => (await source.list(filters, 'all')).items

export const salesApi = {
  /**
   * Create (id null) or change a draft. Creating, confirming and cancelling take an idempotency
   * key (`newActionKey()`), made once per user action and sent again on a retry.
   */
  save: (firmId: string, id: string | null, form: SaleForm, choices: SaleChoices, key: string) =>
    changed(firmId, source.save(id, form, choices, key)),
  confirm: (firmId: string, id: string, input: ConfirmSaleInput, key: string) => changed(firmId, source.confirm(id, input, key)),
  cancel: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancel(id, reason, key)),
  remove: (firmId: string, id: string) => changed(firmId, source.remove(id)),
  /** Vehicle no., client's reference and notes: record only, may change after confirmation. */
  details: (firmId: string, id: string, d: SaleRecord['details']) => changed(firmId, source.details(id, d)),
  /** PRD 10.3: every print and reprint is logged. */
  printed: (id: string, language: 'en' | 'hi', format: 'a4' | 'receipt') => source.printed(id, language, format),
}

type Source = {
  list(f: SaleFilters, page: PageNo): Promise<SalePage>
  get(id: string): Promise<SaleRecord>
  settings(mandiId: string, cropId: string, godownId: string, date: string): Promise<SaleContext>
  save(id: string | null, form: SaleForm, choices: SaleChoices, key: string): Promise<SaleRecord>
  confirm(id: string, input: ConfirmSaleInput, key: string): Promise<SaleRecord>
  cancel(id: string, reason: string, key: string): Promise<SaleRecord>
  remove(id: string): Promise<void>
  details(id: string, d: SaleRecord['details']): Promise<SaleRecord>
  printed(id: string, language: 'en' | 'hi', format: 'a4' | 'receipt'): Promise<void>
}

const blank = (v: string | null | undefined) => (v === null || v === undefined ? '' : v)
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())
const dec = (v: string | null | undefined) => (v === null || v === undefined ? null : new Decimal(v))
const lower = <T extends string>(v: string) => v.toLowerCase() as T
const ZERO = new Decimal(0)

// ====================================================================== backend

type Ref = { id: string; nameEn: string; nameHi: string | null }
type Rounded = { unrounded: string; value: string } | null
type LineWire = {
  key: string; ruleId: string | null; nameEn: string; nameHi: string | null; basis: string; rate: string; treatment: string
  expenseCategoryId: string | null; autoApply: boolean; oneOff: boolean; base: string | null; calculatedUnrounded: string
  calculated: string; removed: boolean; overridden: boolean; overrideAmount: string | null; overrideReason: string | null
  finalAmount: string
}
type StockWire = { availableKg: string; avgCostPerKg: string; value: string } | null
type ClientWire = { id: string; name: string; villageCity: string | null; mobile: string | null } | null
type SaleWire = {
  id: string; saleNo: string | null; saleDate: string; status: string; paymentStatus: string
  client: ClientWire; crop: Ref | null; godown: { id: string; name: string } | null; mandi: Ref | null
  bagCount: number | null; vehicleNo: string | null; clientRef: string | null; notes: string | null
  quantityKg: string | null; rate: string | null; rateUnit: string | null; grossAmount: Rounded
  invoiceDeductionsTotal: string | null; firmChargesTotal: string | null; netReceivable: string | null
  stock: StockWire; costOfGoods: string | null; margin: string | null; lines: LineWire[]
  choices: {
    addedRuleIds: string[]
    oneOffs: { key: string; nameEn: string; nameHi: string | null; amount: string; treatment: string; expenseCategoryId: string | null }[]
    lines: { ruleId: string; removed: boolean; overrideAmount: string | null; overrideReason: string | null }[]
  }
  paidAmount: string; outstanding: string | null
  receipts: { paymentId: string; voucherNo: string; paymentDate: string; amount: string; status: string }[]
  expenses: { id: string; voucherNo: string; categoryNameEn: string | null; amount: string; paymentStatus: string; status: string }[]
  createdByName: string | null; confirmedByName: string | null; confirmedAt: string | null; cancelReason: string | null
  editable: boolean
}
type ListItemWire = {
  id: string; saleNo: string | null; saleDate: string; status: string; paymentStatus: string; client: ClientWire; crop: Ref | null
  godown: { id: string; name: string } | null; quantityKg: string | null; rate: string | null; rateUnit: string | null
  grossAmount: string | null; invoiceDeductionsTotal: string | null; netReceivable: string | null; margin: string | null
  outstanding: string | null; editable: boolean; bagCount: number | null
}
type SettingsWire = {
  charges: { id: string; nameEn: string; nameHi: string | null; basis: string; rate: string; treatment: string; autoApply: boolean; expenseCategoryId: string | null }[]
  stock: StockWire
  awaitingKg: string | null
}

const ref = (r: Ref | null): NameRef | null => (r ? { id: r.id, name_en: r.nameEn, name_hi: r.nameHi } : null)
const rounded = (r: Rounded): RoundedValue | null => {
  if (!r) return null
  const unrounded = new Decimal(r.unrounded)
  const value = new Decimal(r.value)
  return { unrounded, value, rounded: !unrounded.equals(value) }
}
const client = (c: ClientWire) => (c ? { id: c.id, name: c.name, village: blank(c.villageCity), mobile: blank(c.mobile) } : null)
const stockFrom = (s: StockWire) => (s ? { availableKg: new Decimal(s.availableKg), avgCostPerKg: new Decimal(s.avgCostPerKg), value: new Decimal(s.value) } : null)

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
  }
}

function fromWire(w: SaleWire): SaleRecord {
  const lines = w.lines.map(line)
  const qty = dec(w.quantityKg)
  const stock = stockFrom(w.stock)
  const preview: SalePreview = {
    missing: [],
    insufficientStock: false,
    quantityKg: qty,
    grossAmount: rounded(w.grossAmount),
    invoiceLines: lines.filter((l) => l.rule.treatment === 'deduct_from_invoice'),
    firmLines: lines.filter((l) => l.rule.treatment === 'firm_pays'),
    otherLines: lines.filter((l) => l.rule.treatment !== 'deduct_from_invoice' && l.rule.treatment !== 'firm_pays'),
    invoiceDeductionsTotal: new Decimal(w.invoiceDeductionsTotal ?? 0),
    firmChargesTotal: new Decimal(w.firmChargesTotal ?? 0),
    netReceivable: dec(w.netReceivable),
    costOfGoods: dec(w.costOfGoods),
    margin: dec(w.margin),
    stockAfterKg: stock && qty ? stock.availableKg.minus(qty) : null,
  }
  return {
    id: w.id, saleNo: w.saleNo, date: w.saleDate, status: lower(w.status), paymentStatus: lower(w.paymentStatus),
    client: client(w.client), crop: ref(w.crop), godown: w.godown, mandi: ref(w.mandi),
    bagCount: w.bagCount === null ? '' : String(w.bagCount), quantityKg: blank(w.quantityKg), rate: blank(w.rate),
    rateUnit: w.rateUnit === 'PER_KG' ? 'per_kg' : 'per_quintal',
    details: { vehicleNo: blank(w.vehicleNo), clientRef: blank(w.clientRef), notes: blank(w.notes) },
    preview, quantity: qty, grossAmount: preview.grossAmount?.value ?? null, invoiceDeductions: dec(w.invoiceDeductionsTotal),
    netReceivable: preview.netReceivable, costOfGoods: preview.costOfGoods, margin: preview.margin, stock,
    paidAmount: new Decimal(w.paidAmount), outstanding: w.outstanding === null ? ZERO : new Decimal(w.outstanding),
    choices: {
      addedRuleIds: w.choices.addedRuleIds,
      oneOffs: w.choices.oneOffs.map((o) => ({ id: o.key, nameEn: o.nameEn, nameHi: o.nameHi ?? undefined, basis: 'fixed' as const,
        rate: o.amount, treatment: lower(o.treatment), autoApply: true, oneOff: true, expenseCategory: o.expenseCategoryId ?? undefined })),
      lines: w.choices.lines.map((l) => ({ ruleId: l.ruleId, removed: l.removed || undefined,
        overrideAmount: l.overrideAmount ?? undefined, overrideReason: l.overrideReason ?? undefined })),
    },
    receipts: w.receipts.filter((a) => a.status === 'ACTIVE')
      .map((a) => ({ id: a.paymentId, voucherNo: a.voucherNo, date: a.paymentDate, amount: new Decimal(a.amount) })),
    expenses: w.expenses.map((e) => ({ id: e.id, voucherNo: e.voucherNo, category: blank(e.categoryNameEn), amount: new Decimal(e.amount),
      paid: e.paymentStatus === 'PAID', cancelled: e.status === 'CANCELLED' })),
    createdBy: blank(w.createdByName), confirmedBy: w.confirmedByName, confirmedAt: w.confirmedAt, cancelReason: w.cancelReason,
    editable: w.editable,
  }
}

const listItem = (w: ListItemWire): SaleRecord => fromWire({
  ...w, mandi: null, vehicleNo: null, clientRef: null, notes: null,
  grossAmount: w.grossAmount === null ? null : { unrounded: w.grossAmount, value: w.grossAmount }, firmChargesTotal: null,
  stock: null, costOfGoods: null, lines: [], choices: { addedRuleIds: [], oneOffs: [], lines: [] }, paidAmount: '0', receipts: [],
  expenses: [], createdByName: null, confirmedByName: null, confirmedAt: null, cancelReason: null,
})

function settingsFromWire(w: SettingsWire): SaleContext {
  return {
    settings: {
      charges: w.charges.map((c) => ({ id: c.id, nameEn: c.nameEn, nameHi: c.nameHi ?? undefined, basis: lower(c.basis), rate: c.rate,
        treatment: lower(c.treatment), autoApply: c.autoApply, expenseCategory: c.expenseCategoryId ?? undefined })),
    },
    stock: w.stock ? { availableKg: w.stock.availableKg, avgCostPerKg: w.stock.avgCostPerKg, valueRs: w.stock.value } : null,
    awaitingKg: dec(w.awaitingKg),
  }
}

const whole = (v: string) => (orNull(v) === null ? null : Number(v.trim()))

function toWire(f: SaleForm, c: SaleChoices) {
  return {
    saleDate: f.date, clientId: orNull(f.clientId), cropId: orNull(f.cropId), godownId: orNull(f.godownId), mandiId: orNull(f.mandiId),
    quantityKg: orNull(f.quantityKg), rate: orNull(f.rate), rateUnit: f.rateUnit.toUpperCase(), bagCount: whole(f.bagCount),
    addedRuleIds: c.addedRuleIds,
    oneOffs: c.oneOffs.map((o) => ({ key: o.id, nameEn: o.nameEn, nameHi: o.nameHi ?? null, amount: o.rate,
      treatment: o.treatment.toUpperCase(), expenseCategoryId: o.expenseCategory ?? null })),
    lines: c.lines.filter((l) => l.removed || l.overrideAmount !== undefined)
      .map((l) => ({ ruleId: l.ruleId, removed: Boolean(l.removed), overrideAmount: l.overrideAmount ?? null, overrideReason: l.overrideReason ?? null })),
    vehicleNo: orNull(f.vehicleNo), clientRef: orNull(f.clientRef), notes: orNull(f.notes),
  }
}

const query = (f: SaleFilters, page: PageNo) => {
  const p = pageParams(page, PAGE_SIZE)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.crop) p.set('cropId', f.crop)
  if (f.godown) p.set('godownId', f.godown)
  if (f.q.trim()) p.set('q', f.q.trim())
  if (f.status) p.set('status', f.status.toUpperCase())
  if (f.payment) p.set('paymentStatus', f.payment.toUpperCase())
  if (f.client) p.set('clientId', f.client)
  return p.toString()
}

const backend: Source = {
  list: async (f, page) => {
    const r = await apiGet<{ items: ListItemWire[]; total: number; page: number; size: number }>(`/api/v1/sales?${query(f, page)}`)
    return { items: r.items.map(listItem), total: r.total, page: r.page, size: r.size }
  },
  get: async (id) => fromWire(await apiGet<SaleWire>(`/api/v1/sales/${id}`)),
  settings: async (mandiId, cropId, godownId, date) => {
    const p = new URLSearchParams({ date })
    if (mandiId) p.set('mandiId', mandiId)
    if (cropId) p.set('cropId', cropId)
    if (godownId) p.set('godownId', godownId)
    return settingsFromWire(await apiGet<SettingsWire>(`/api/v1/sales/settings?${p}`))
  },
  save: async (id, form, choices, key) => fromWire(id === null
    ? await apiSend<SaleWire>('POST', '/api/v1/sales', toWire(form, choices), { idempotencyKey: key })
    : await apiSend<SaleWire>('PUT', `/api/v1/sales/${id}`, toWire(form, choices))),
  confirm: async (id, i, key) => fromWire(await apiSend<SaleWire>('POST', `/api/v1/sales/${id}/confirm`,
    { expectedNetReceivable: i.expectedNetReceivable, expenseMoneyAccountId: i.expenseAccountId }, { idempotencyKey: key })),
  cancel: async (id, reason, key) =>
    fromWire(await apiSend<SaleWire>('POST', `/api/v1/sales/${id}/cancel`, { reason }, { idempotencyKey: key })),
  remove: async (id) => { await apiSend<void>('DELETE', `/api/v1/sales/${id}`) },
  details: async (id, d) => fromWire(await apiSend<SaleWire>('PUT', `/api/v1/sales/${id}/details`,
    { vehicleNo: orNull(d.vehicleNo), clientRef: orNull(d.clientRef), notes: orNull(d.notes) })),
  printed: async (id, language, format) => {
    await apiSend<void>('POST', `/api/v1/sales/${id}/print`, { language: language.toUpperCase(), format: format.toUpperCase() })
  },
}

// ====================================================================== demo

function fromSample(s: SampleSale): SaleRecord {
  const c = findClientById(s.clientId)
  const crop = sampleCrops.find((x) => x.id === s.cropId)
  const godown = sampleGodowns.find((g) => g.id === s.godownId)
  const mandi = sampleMandis[0]
  const held = stockOf(s.godownId, s.cropId)
  const draft = s.status === 'draft'
  return {
    id: s.id, saleNo: s.saleNo, date: s.date, status: s.status, paymentStatus: s.paymentStatus,
    client: c ? { id: c.id, name: c.name, village: c.village, mobile: c.mobile } : null,
    crop: crop ? { id: crop.id, name_en: crop.name_en, name_hi: crop.name_hi ?? null } : null,
    godown: godown ? { id: godown.id, name: godown.name_en } : null,
    mandi: mandi ? { id: mandi.id, name_en: mandi.name_en, name_hi: mandi.name_hi ?? null } : null,
    bagCount: s.bagCount ?? '', quantityKg: s.quantityKg, rate: s.rate, rateUnit: 'per_quintal',
    details: { vehicleNo: s.details?.vehicleNo ?? '', clientRef: s.details?.clientRef ?? '', notes: '' },
    preview: s.preview, quantity: s.quantity, grossAmount: s.grossAmount, invoiceDeductions: s.invoiceDeductions,
    netReceivable: s.netReceivable, costOfGoods: draft ? null : s.costOfGoods, margin: draft ? null : s.margin,
    stock: { availableKg: held.availableKg, avgCostPerKg: held.avgCostPerKg, value: held.value },
    paidAmount: s.receivedAmount, outstanding: s.outstanding,
    choices: { addedRuleIds: [], oneOffs: [], lines: [] },
    receipts: clientReceipts.filter((r) => r.allocations.some((a) => a.saleId === s.id))
      .map((r) => ({ id: r.id, voucherNo: r.voucherNo, date: r.date, amount: r.allocations.find((a) => a.saleId === s.id)!.amount })),
    expenses: [],
    createdBy: s.createdBy, confirmedBy: s.confirmedBy ?? null, confirmedAt: s.confirmedAt ?? null, cancelReason: s.cancelReason ?? null,
    editable: draft,
  }
}

const notFound = () => new ApiError(404, 'SALE_NOT_FOUND', 'Sale not found.', [], null)

const demo: Source = {
  list: async (f, page) => {
    const q = f.q.trim().toLowerCase()
    const name = (id: string) => allClients().find((x) => x.id === id)?.name.toLowerCase() ?? ''
    const found = sampleSales.filter((s) => (!f.from || s.date >= f.from) && (!f.to || s.date <= f.to)
      && (!f.crop || s.cropId === f.crop) && (!f.godown || s.godownId === f.godown)
      && (!f.status || s.status === f.status) && (!f.payment || (s.status === 'confirmed' && s.paymentStatus === f.payment))
      && (!f.client || s.clientId === f.client)
      && (!q || name(s.clientId).includes(q) || (s.saleNo ?? '').toLowerCase().includes(q)))
    return { items: pageOf(found, page, PAGE_SIZE).map(fromSample), total: found.length, page: page === 'all' ? 1 : page, size: PAGE_SIZE }
  },
  get: async (id) => {
    const s = findSale(id)
    if (!s) throw notFound()
    return fromSample(s)
  },
  settings: async (mandiId, cropId, godownId) => {
    const held = cropId && godownId ? stockOf(godownId, cropId) : null
    // Bought but not yet received into a godown (on_receipt firms): cannot be sold (PRD 11.2)
    const awaiting = cropId ? samplePurchases.filter((p) => p.status === 'confirmed' && p.cropId === cropId && p.stockStatus !== 'received')
      .reduce((sum, p) => sum.plus(p.netWeightKg), ZERO) : null
    return {
      settings: mandiId ? sampleSettings : { charges: [] },
      stock: held ? { availableKg: held.availableKg, avgCostPerKg: held.avgCostPerKg, valueRs: held.value } : null,
      awaitingKg: awaiting,
    }
  },
  // Design preview: nothing is stored; the screen says so.
  save: async (id) => {
    const s = id ? findSale(id) : sampleSales.find((x) => x.status === 'draft')
    if (!s) throw notFound()
    return fromSample(s)
  },
  confirm: async (id) => fromSample(findSale(id) ?? sampleSales.find((x) => x.status === 'confirmed')!),
  cancel: async (id) => {
    if (currentUser.role !== 'owner') throw new ApiError(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.', [], null)
    return demo.get(id)
  },
  remove: async () => {},
  details: async (id) => demo.get(id),
  printed: async () => {},
}

const source: Source = USE_BACKEND ? backend : demo
