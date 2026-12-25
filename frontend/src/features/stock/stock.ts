import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { pageOf, pageParams, type PageNo } from '@/services/api/paging'
import { crops as sampleCrops, godowns as sampleGodowns } from '@/mocks/data'
import { stockBalances, stockMovements, type MovementType } from '@/mocks/stock'
import { purchases as samplePurchases } from '@/mocks/transactions'
import { allFarmers } from '@/mocks/farmerStore'

/**
 * Stock (PRD 11, 19.3), for both modes (app/config.ts):
 *
 * - Backend: /api/v1/stock (holdings and grain not yet received), /api/v1/stock/movements (the
 *   register), /api/v1/stock/transfers, /api/v1/stock/adjustments and /api/v1/stock/bag-corrections
 *   (record and cancel).
 *   Quantities come only from movements; nobody types a stock figure.
 * - Demo: the sample stock ledger; transfers and adjustments are not stored.
 */

export type { MovementType }
export type GodownRef = { id: string; name: string }
/** `name_en` / `name_hi` so `pickName` reads it. */
export type CropRef = { id: string; name_en: string; name_hi: string | null }

export type Holding = { godown: GodownRef; crop: CropRef; kg: Decimal; bags: number; avgCostPerKg: Decimal; value: Decimal }
export type AwaitingStock = {
  purchaseId: string; billNo: string; parchi: string; date: string; farmer: { id: string; name: string } | null; godown: GodownRef | null
  crop: CropRef; netWeightKg: Decimal; receivedKg: Decimal; pendingKg: Decimal
}
export type StockOverview = { holdings: Holding[]; awaiting: AwaitingStock[] }

export type AdjustmentReason = 'moisture_loss' | 'damage' | 'count_correction' | 'other'
export type BagReason = 'merged' | 'split' | 'torn' | 'counting_mistake'
export type MovementSource = 'purchase' | 'sale' | 'transfer' | 'adjustment' | 'bag_correction' | 'opening'
export type MovementRow = {
  /** Unique on its page. */
  key: string
  date: string
  type: MovementType
  godown: GodownRef
  crop: CropRef
  /** Signed: + into the godown, - out of it. */
  kg: Decimal
  /** Signed full bags; null when none were entered. A bag correction has only this. */
  bags: number | null
  costPerKg: Decimal
  /** Signed value at cost. */
  value: Decimal
  /** This godown + crop after the movement. */
  balanceKg: Decimal
  source: MovementSource | null
  /** The purchase, sale, transfer, adjustment or opening balance entry. */
  sourceId: string | null
  /** Purchase or sale number; '' otherwise. */
  ref: string
  /** A transfer's other godown. */
  otherGodown: GodownRef | null
  reason: AdjustmentReason | null
  bagReason: BagReason | null
  /** A transfer, adjustment or bag correction still in force, so it may be cancelled. */
  cancellable: boolean
  reversal: boolean
}
export type MovementFilters = { from: string; to: string; godown: string; crop: string; type: string }
export type MovementPage = { items: MovementRow[]; total: number; page: number; size: number }

export type TransferInput = { date: string; cropId: string; fromGodownId: string; toGodownId: string; kg: string; bags: string; notes: string }
export type AdjustmentInput = { date: string; godownId: string; cropId: string; kg: string; reason: AdjustmentReason; notes: string }
/** `counted`: full bags, as typed; `shown`: the count on screen, so a change meanwhile is noticed. */
export type BagCountInput = { godownId: string; cropId: string; counted: string; shown: number; reason: BagReason; notes: string }

export const MOVEMENTS_PAGE_SIZE = 50

const NOTHING = { kg: new Decimal(0), value: new Decimal(0), avgCostPerKg: new Decimal(0), bags: 0 }

/** What a godown holds of a crop now (zero when nothing). */
export function holdingOf(holdings: Holding[], godownId: string, cropId: string): Pick<Holding, 'kg' | 'value' | 'avgCostPerKg' | 'bags'> {
  return holdings.find((h) => h.godown.id === godownId && h.crop.id === cropId) ?? NOTHING
}

const keys = {
  overview: (firmId: string | undefined, godown: string, crop: string) => ['stock', firmId, 'overview', godown, crop] as const,
  movements: (firmId: string | undefined, f: MovementFilters, page: number) => ['stock', firmId, 'movements', f, page] as const,
}

/** Holdings (optionally one godown's or one crop's) and purchases not yet received. */
export function useStock(firmId: string | undefined, godown = '', crop = '') {
  return useQuery({
    queryKey: keys.overview(firmId, godown, crop),
    queryFn: () => source.overview(godown, crop),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

export function useStockMovements(firmId: string | undefined, filters: MovementFilters, page: number) {
  return useQuery({
    queryKey: keys.movements(firmId, filters, page),
    queryFn: () => source.movements(filters, page, MOVEMENTS_PAGE_SIZE),
    enabled: firmId !== undefined,
    placeholderData: (previous) => previous,
  })
}

/** After stock moves: holdings, the register, godowns' stock and what a sale can take. */
async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all(['stock', 'godowns', 'sales'].map((k) => queryClient.invalidateQueries({ queryKey: [k, firmId] })))
  return value
}

/** Each takes an idempotency key (`newActionKey()`), made once per user action and sent again on a retry. */
/** Every movement that matches, for a file. */
export const loadAllMovements = async (filters: MovementFilters) => (await source.movements(filters, 'all', 0)).items

export const stockApi = {
  /** Any member: the grain moves at the source godown's average cost; nothing is posted. */
  transfer: (firmId: string, input: TransferInput, key: string) => changed(firmId, source.transfer(input, key)),
  /** Owner only: the grain goes back; refused if the receiving godown no longer holds it. */
  cancelTransfer: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancelTransfer(id, reason, key)),
  /** Owner only: a stock gain or loss at the average cost. */
  adjust: (firmId: string, input: AdjustmentInput, key: string) => changed(firmId, source.adjust(input, key)),
  cancelAdjustment: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancelAdjustment(id, reason, key)),
  /** Sets the bag count to the full bags counted, today; weight, value and books stay. */
  correctBags: (firmId: string, input: BagCountInput, key: string) => changed(firmId, source.correctBags(input, key)),
  cancelBagCorrection: (firmId: string, id: string, reason: string, key: string) => changed(firmId, source.cancelBagCorrection(id, reason, key)),
  /** The count changed while the dialog was open: read it again. */
  refresh: (firmId: string) => queryClient.invalidateQueries({ queryKey: ['stock', firmId] }),
}

type Source = {
  overview(godown: string, crop: string): Promise<StockOverview>
  movements(f: MovementFilters, page: PageNo, size: number): Promise<MovementPage>
  transfer(input: TransferInput, key: string): Promise<void>
  cancelTransfer(id: string, reason: string, key: string): Promise<void>
  adjust(input: AdjustmentInput, key: string): Promise<void>
  cancelAdjustment(id: string, reason: string, key: string): Promise<void>
  correctBags(input: BagCountInput, key: string): Promise<void>
  cancelBagCorrection(id: string, reason: string, key: string): Promise<void>
}

const ZERO = new Decimal(0)
const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

type GodownWire = { id: string; name: string }
type CropWire = { id: string; nameEn: string; nameHi: string | null }
type OverviewWire = {
  holdings: { godown: GodownWire; crop: CropWire; quantityKg: string; bagCount: number; avgCostPerKg: string; value: string }[]
  awaiting: { purchaseId: string; purchaseNo: string; lotRef: string | null; purchaseDate: string; farmerId: string | null; farmerName: string | null
    godown: GodownWire | null; crop: CropWire; netWeightKg: string; receivedKg: string; pendingKg: string }[]
}
type MovementWire = {
  date: string; type: string; godown: GodownWire; crop: CropWire; quantityKg: string; bagCount: number | null; costPerKg: string
  value: string; balanceKg: string; sourceKind: string | null; sourceId: string | null; ref: string | null
  otherGodown: GodownWire | null; reason: string | null; bagReason: string | null; sourceStatus: string | null; reversal: boolean
}

const crop = (w: CropWire): CropRef => ({ id: w.id, name_en: w.nameEn, name_hi: w.nameHi })
const SOURCES: Record<string, MovementSource> = {
  PURCHASE: 'purchase', SALE: 'sale', TRANSFER: 'transfer', ADJUSTMENT: 'adjustment', BAG_CORRECTION: 'bag_correction', OPENING_BALANCE: 'opening',
}

const movementQuery = (f: MovementFilters, page: PageNo, size: number) => {
  const p = pageParams(page, size)
  if (f.from) p.set('from', f.from)
  if (f.to) p.set('to', f.to)
  if (f.godown) p.set('godownId', f.godown)
  if (f.crop) p.set('cropId', f.crop)
  if (f.type) p.set('type', f.type.toUpperCase())
  return p.toString()
}

const backend: Source = {
  overview: async (godown, cropId) => {
    const p = new URLSearchParams()
    if (godown) p.set('godownId', godown)
    if (cropId) p.set('cropId', cropId)
    const w = await apiGet<OverviewWire>(`/api/v1/stock${p.size ? `?${p}` : ''}`)
    return {
      holdings: w.holdings.map((h) => ({ godown: h.godown, crop: crop(h.crop), kg: new Decimal(h.quantityKg), bags: h.bagCount,
        avgCostPerKg: new Decimal(h.avgCostPerKg), value: new Decimal(h.value) })),
      awaiting: w.awaiting.map((a) => ({ purchaseId: a.purchaseId, billNo: a.purchaseNo, parchi: a.lotRef ?? '', date: a.purchaseDate,
        farmer: a.farmerId ? { id: a.farmerId, name: a.farmerName ?? '' } : null, godown: a.godown, crop: crop(a.crop),
        netWeightKg: new Decimal(a.netWeightKg), receivedKg: new Decimal(a.receivedKg), pendingKg: new Decimal(a.pendingKg) })),
    }
  },
  movements: async (f, page, size) => {
    const w = await apiGet<{ items: MovementWire[]; total: number; page: number; size: number }>(
      `/api/v1/stock/movements?${movementQuery(f, page, size)}`)
    return {
      items: w.items.map((m, i) => ({
        key: `${page}-${i}`, date: m.date, type: m.type.toLowerCase() as MovementType, godown: m.godown, crop: crop(m.crop),
        kg: new Decimal(m.quantityKg), bags: m.bagCount, costPerKg: new Decimal(m.costPerKg), value: new Decimal(m.value),
        balanceKg: new Decimal(m.balanceKg), source: m.sourceKind ? SOURCES[m.sourceKind] ?? null : null, sourceId: m.sourceId,
        ref: m.ref ?? '', otherGodown: m.otherGodown, reason: m.reason ? (m.reason.toLowerCase() as AdjustmentReason) : null,
        bagReason: m.bagReason ? (m.bagReason.toLowerCase() as BagReason) : null,
        cancellable: m.sourceStatus === 'ACTIVE' && !m.reversal, reversal: m.reversal,
      })),
      total: w.total, page: w.page, size: w.size,
    }
  },
  transfer: async (i, key) => {
    await apiSend('POST', '/api/v1/stock/transfers', {
      transferDate: i.date, cropId: i.cropId, fromGodownId: i.fromGodownId, toGodownId: i.toGodownId, quantityKg: i.kg.trim(),
      bagCount: i.bags.trim() === '' ? null : Number(i.bags), notes: orNull(i.notes),
    }, { idempotencyKey: key })
  },
  cancelTransfer: async (id, reason, key) => {
    await apiSend('POST', `/api/v1/stock/transfers/${id}/cancel`, { reason }, { idempotencyKey: key })
  },
  adjust: async (i, key) => {
    await apiSend('POST', '/api/v1/stock/adjustments', {
      adjustmentDate: i.date, godownId: i.godownId, cropId: i.cropId, quantityKg: i.kg.trim(), reason: i.reason.toUpperCase(),
      notes: orNull(i.notes),
    }, { idempotencyKey: key })
  },
  cancelAdjustment: async (id, reason, key) => {
    await apiSend('POST', `/api/v1/stock/adjustments/${id}/cancel`, { reason }, { idempotencyKey: key })
  },
  correctBags: async (i, key) => {
    await apiSend('POST', '/api/v1/stock/bag-corrections', {
      godownId: i.godownId, cropId: i.cropId, countedBags: Number(i.counted), expectedBags: i.shown, reason: i.reason.toUpperCase(),
      notes: orNull(i.notes),
    }, { idempotencyKey: key })
  },
  cancelBagCorrection: async (id, reason, key) => {
    await apiSend('POST', `/api/v1/stock/bag-corrections/${id}/cancel`, { reason }, { idempotencyKey: key })
  },
}

// ====================================================================== demo

const demoGodown = (id: string): GodownRef => ({ id, name: sampleGodowns.find((g) => g.id === id)?.name_en ?? '' })
const demoCrop = (id: string): CropRef => {
  const c = sampleCrops.find((x) => x.id === id)
  return { id, name_en: c?.name_en ?? '', name_hi: c?.name_hi ?? null }
}
const linkSource = (link?: string): { source: MovementSource | null; sourceId: string | null } => {
  const m = link?.match(/^\/(purchases|sales)\/(.+)$/)
  return m ? { source: m[1] === 'purchases' ? 'purchase' : 'sale', sourceId: m[2] } : { source: null, sourceId: null }
}

const notSaved = () => new ApiError(400, 'DEMO_NOT_SAVED', 'Not saved in the design preview.', [], null)

const demo: Source = {
  overview: async (godown, cropId) => ({
    holdings: stockBalances.filter((b) => (!godown || b.godownId === godown) && (!cropId || b.cropId === cropId))
      .map((b) => ({ godown: demoGodown(b.godownId), crop: demoCrop(b.cropId), kg: b.kg, bags: b.bags, avgCostPerKg: b.avgCostPerKg, value: b.value }))
      .sort((a, b) => a.godown.name.localeCompare(b.godown.name) || a.crop.name_en.localeCompare(b.crop.name_en)),
    awaiting: samplePurchases.filter((p) => p.status === 'confirmed' && p.stockStatus !== 'received'
      && (!godown || p.godownId === godown) && (!cropId || p.cropId === cropId))
      .map((p) => {
        const f = allFarmers().find((x) => x.id === p.farmerId)
        return { purchaseId: p.id, billNo: p.billNo ?? '', parchi: p.details?.lotRef ?? '', date: p.date, farmer: f ? { id: f.id, name: f.name } : null,
          godown: p.godownId ? demoGodown(p.godownId) : null, crop: demoCrop(p.cropId), netWeightKg: p.netWeightKg, receivedKg: ZERO,
          pendingKg: p.netWeightKg }
      }),
  }),
  movements: async (f, page, size) => {
    const found = stockMovements
      .filter((m) => (!f.from || m.date >= f.from) && (!f.to || m.date <= f.to) && (!f.godown || m.godownId === f.godown)
        && (!f.crop || m.cropId === f.crop) && (!f.type || m.type === f.type))
      .slice().reverse()
    return {
      items: pageOf(found, page, size).map((m) => ({
        key: m.id, date: m.date, type: m.type, godown: demoGodown(m.godownId), crop: demoCrop(m.cropId), kg: m.kg, bags: m.bags,
        costPerKg: m.costPerKg, value: m.value, balanceKg: m.balanceKg,
        ...(m.type === 'bag_correction' ? { source: 'bag_correction' as const, sourceId: m.id } : linkSource(m.link)),
        ref: m.link ? m.ref : '', otherGodown: null, reason: null, bagReason: m.type === 'bag_correction' ? (m.ref as BagReason) : null, cancellable: false, reversal: m.type === 'reversal',
      })),
      total: found.length, page: page === 'all' ? 1 : page, size,
    }
  },
  // Design preview: nothing is stored; the dialogs say so.
  transfer: async () => { throw notSaved() },
  cancelTransfer: async () => { throw notSaved() },
  adjust: async () => { throw notSaved() },
  cancelAdjustment: async () => { throw notSaved() },
  correctBags: async () => { throw notSaved() },
  cancelBagCorrection: async () => { throw notSaved() },
}

const source: Source = USE_BACKEND ? backend : demo
