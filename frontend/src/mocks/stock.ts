/**
 * STATIC DESIGN DATA - sales, client receipts and the stock ledger.
 *
 * Stock is never typed in: every opening balance, purchase receipt, sale, transfer and
 * adjustment is a movement, replayed in date order (PRD 11.6). Each godown + crop keeps a
 * weighted average cost (PRD 11.3): receipts add at their cost (purchase gross amount / net
 * weight), sales and transfers out leave at the current average. A sale's cost of goods is the
 * average at the moment of that sale, and its amounts come from the real sale calculation.
 */
import Decimal from 'decimal.js'
import { previewSale, type SalePreview } from '@/features/sales/calculation/saleCalculation'
import {
  clients, firms, openingPartyBalances, openingStock, saleSettings, stockAdjustments, stockBagCorrections, stockTransfers, TODAY,
  type DocumentStatus, type PaymentStatus,
} from './data'
import { purchases } from './transactions'

const ZERO = new Decimal(0)
const round2 = (d: Decimal) => d.toDecimalPlaces(2, Decimal.ROUND_HALF_UP)

// ------------------------------------------------------------------ sales (inputs)
type SaleInputRow = {
  id: string
  date: string
  saleNo: string | null
  clientId: string
  cropId: string
  godownId: string
  quantityKg: string
  rate: string
  bagCount?: string
  status: DocumentStatus
  /** Received from the client: none, all, or an amount. */
  received: 'none' | 'full' | string
  details?: { vehicleNo?: string; clientRef?: string }
  createdBy: string
  confirmedBy?: string
  confirmedAt?: string
  cancelReason?: string
}

const saleInputs: SaleInputRow[] = [
  { id: 's36', date: '2026-11-29', saleNo: null, clientId: 'k4', cropId: 'c3', godownId: 'g1', quantityKg: '2000', rate: '2300', status: 'draft', received: 'none', createdBy: 'Sunil (staff)' },
  { id: 's41', date: '2026-11-29', saleNo: 'S/2026-27/0041', clientId: 'k1', cropId: 'c1', godownId: 'g1', quantityKg: '10000', rate: '2675', bagCount: '200', status: 'confirmed', received: 'none', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-29T15:20:00+05:30', details: { vehicleNo: 'PB10 GH 3301', clientRef: 'SGFM/PO/1182' } },
  { id: 's40', date: '2026-11-27', saleNo: 'S/2026-27/0040', clientId: 'k2', cropId: 'c2', godownId: 'g1', quantityKg: '8000', rate: '2490', status: 'confirmed', received: '150000', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-27T17:05:00+05:30' },
  { id: 's39', date: '2026-11-25', saleNo: 'S/2026-27/0039', clientId: 'k1', cropId: 'c1', godownId: 'g2', quantityKg: '5000', rate: '2600', status: 'confirmed', received: 'full', createdBy: 'Sunil (staff)', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-25T16:40:00+05:30' },
  { id: 's38', date: '2026-11-23', saleNo: 'S/2026-27/0038', clientId: 'k3', cropId: 'c2', godownId: 'g1', quantityKg: '6000', rate: '2420', status: 'cancelled', received: 'none', createdBy: 'Sunil (staff)', confirmedBy: 'Sunil (staff)', confirmedAt: '2026-11-23T12:10:00+05:30', cancelReason: 'Mill cancelled the order before dispatch' },
  { id: 's37', date: '2026-11-20', saleNo: 'S/2026-27/0037', clientId: 'k3', cropId: 'c2', godownId: 'g1', quantityKg: '4000', rate: '2430', status: 'confirmed', received: 'full', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-20T18:00:00+05:30' },
]

export type Sale = SaleInputRow & {
  rateUnit: 'per_quintal'
  preview: SalePreview
  quantity: Decimal
  grossAmount: Decimal
  invoiceDeductions: Decimal
  netReceivable: Decimal
  costOfGoods: Decimal
  margin: Decimal
  receivedAmount: Decimal
  outstanding: Decimal
  paymentStatus: PaymentStatus
}

// ------------------------------------------------------------------ stock ledger
export type MovementType = 'opening' | 'purchase_receipt' | 'sale_dispatch' | 'transfer_out' | 'transfer_in' | 'adjustment' | 'reversal' | 'bag_correction'

export type StockMovement = {
  id: string
  date: string
  type: MovementType
  godownId: string
  cropId: string
  /** Signed: + into the godown, - out of it. */
  kg: Decimal
  /** Signed full bags. */
  bags: number
  costPerKg: Decimal
  /** Signed value at cost. */
  value: Decimal
  ref: string
  link?: string
  /** Balance of this godown + crop after the movement. */
  balanceKg: Decimal
}

export type StockBalance = { godownId: string; cropId: string; kg: Decimal; bags: number; value: Decimal; avgCostPerKg: Decimal }

type Event =
  | { date: string; order: number; kind: 'opening'; row: (typeof openingStock)[number] }
  | { date: string; order: number; kind: 'receipt'; purchase: (typeof purchases)[number] }
  | { date: string; order: number; kind: 'transfer'; row: (typeof stockTransfers)[number] }
  | { date: string; order: number; kind: 'adjustment'; row: (typeof stockAdjustments)[number] }
  | { date: string; order: number; kind: 'bags'; row: (typeof stockBagCorrections)[number] }
  | { date: string; order: number; kind: 'sale'; row: SaleInputRow }

const goLive = firms[0].goLiveDate
const events: Event[] = [
  ...openingStock.map((row) => ({ date: goLive, order: 0, kind: 'opening' as const, row })),
  ...purchases.filter((p) => p.status === 'confirmed' && p.stockStatus === 'received').map((purchase) => ({ date: purchase.date, order: 1, kind: 'receipt' as const, purchase })),
  ...stockTransfers.map((row) => ({ date: row.date, order: 2, kind: 'transfer' as const, row })),
  ...stockAdjustments.map((row) => ({ date: row.date, order: 3, kind: 'adjustment' as const, row })),
  ...stockBagCorrections.map((row) => ({ date: row.date, order: 3, kind: 'bags' as const, row })),
  ...saleInputs.filter((s) => s.status !== 'draft').map((row) => ({ date: row.date, order: 4, kind: 'sale' as const, row })),
].sort((a, b) => (a.date === b.date ? a.order - b.order : a.date.localeCompare(b.date)))

const balances = new Map<string, { kg: Decimal; value: Decimal; bags: number }>()
const key = (g: string, c: string) => `${g}|${c}`
const bal = (g: string, c: string) => balances.get(key(g, c)) ?? { kg: ZERO, value: ZERO, bags: 0 }
const avgOf = (b: { kg: Decimal; value: Decimal }) => (b.kg.gt(0) ? b.value.div(b.kg) : ZERO)

export const stockMovements: StockMovement[] = []
const saleResults = new Map<string, SalePreview>()
let seq = 0
/** Full 50 kg bags, for the sample rows that give no bag count. */
const bagsOf = (kg: Decimal) => kg.div(50).trunc().toNumber()

function move(date: string, type: MovementType, godownId: string, cropId: string, kg: Decimal, value: Decimal, ref: string, link?: string, bags = bagsOf(kg)) {
  const b = bal(godownId, cropId)
  const next = { kg: b.kg.plus(kg), value: b.value.plus(value), bags: Math.max(0, b.bags + bags) }
  if (next.kg.isZero()) { next.value = ZERO; next.bags = 0 }
  balances.set(key(godownId, cropId), next)
  stockMovements.push({ id: `m${++seq}`, date, type, godownId, cropId, kg, bags, value, costPerKg: kg.isZero() ? ZERO : value.div(kg).abs(), ref, link, balanceKg: next.kg })
}

for (const e of events) {
  if (e.kind === 'opening') {
    const kg = new Decimal(e.row.kg)
    move(e.date, 'opening', e.row.godownId, e.row.cropId, kg, round2(kg.times(e.row.costPerKg)), 'Opening balance')
  } else if (e.kind === 'receipt') {
    const p = e.purchase   // PRD 11.3: cost = gross purchase amount / net weight -> value = gross amount
    move(e.date, 'purchase_receipt', p.godownId, p.cropId, p.netWeightKg, p.grossAmount, p.billNo!, `/purchases/${p.id}`, Number(p.bagCount))
  } else if (e.kind === 'transfer') {
    const kg = new Decimal(e.row.kg)
    const cost = round2(kg.times(avgOf(bal(e.row.fromGodownId, e.row.cropId))))
    move(e.date, 'transfer_out', e.row.fromGodownId, e.row.cropId, kg.neg(), cost.neg(), e.row.id.toUpperCase())
    move(e.date, 'transfer_in', e.row.toGodownId, e.row.cropId, kg, cost, e.row.id.toUpperCase())
  } else if (e.kind === 'adjustment') {
    const kg = new Decimal(e.row.kg)
    move(e.date, 'adjustment', e.row.godownId, e.row.cropId, kg, round2(kg.times(avgOf(bal(e.row.godownId, e.row.cropId)))), e.row.id.toUpperCase())
  } else if (e.kind === 'bags') {
    move(e.date, 'bag_correction', e.row.godownId, e.row.cropId, ZERO, ZERO, e.row.reason, undefined, e.row.bags)
  } else {
    const s = e.row
    const b = bal(s.godownId, s.cropId)
    const preview = previewSale({ quantityKg: s.quantityKg, rate: s.rate, rateUnit: 'per_quintal', bagCount: s.bagCount, stock: { availableKg: b.kg, avgCostPerKg: avgOf(b), valueRs: b.value } }, saleSettings)
    saleResults.set(s.id, preview)
    const kg = new Decimal(s.quantityKg)
    move(s.date, 'sale_dispatch', s.godownId, s.cropId, kg.neg(), preview.costOfGoods!.neg(), s.saleNo!, `/sales/${s.id}`)
    // A cancelled sale is reversed on its own date (PRD 20.3): the stock comes back at the same cost.
    if (s.status === 'cancelled') move(s.date, 'reversal', s.godownId, s.cropId, kg, preview.costOfGoods!, s.saleNo!, `/sales/${s.id}`)
  }
}

export const stockBalances: StockBalance[] = [...balances.entries()]
  .map(([k, v]) => { const [godownId, cropId] = k.split('|'); return { godownId, cropId, kg: v.kg, bags: v.bags, value: v.value, avgCostPerKg: avgOf(v) } })
  .filter((b) => !b.kg.isZero())

export function stockOf(godownId: string, cropId: string) {
  const b = bal(godownId, cropId)
  return { availableKg: b.kg, avgCostPerKg: avgOf(b), value: b.value, valueRs: b.value }
}

// ------------------------------------------------------------------ sales (calculated)
export const sales: Sale[] = saleInputs.map((row) => {
  const preview = saleResults.get(row.id)
    ?? previewSale({ quantityKg: row.quantityKg, rate: row.rate, rateUnit: 'per_quintal', bagCount: row.bagCount, stock: stockOf(row.godownId, row.cropId) }, saleSettings)
  const net = preview.netReceivable!
  const receivedAmount = row.received === 'full' ? net : row.received === 'none' ? ZERO : new Decimal(row.received)
  return {
    ...row, rateUnit: 'per_quintal', preview,
    quantity: new Decimal(row.quantityKg), grossAmount: preview.grossAmount!.value, invoiceDeductions: preview.invoiceDeductionsTotal,
    netReceivable: net, costOfGoods: preview.costOfGoods!, margin: preview.margin!,
    receivedAmount, outstanding: net.minus(receivedAmount),
    paymentStatus: receivedAmount.isZero() ? 'unpaid' : receivedAmount.gte(net) ? 'paid' : 'partially_paid',
  }
})
export const findSale = (id: string) => sales.find((s) => s.id === id)

// ------------------------------------------------------------------ client receipts (PRD 14.6)
export type ClientReceipt = {
  id: string; voucherNo: string; date: string; clientId: string; amount: Decimal
  mode: 'cash' | 'upi' | 'neft_rtgs' | 'cheque'; accountId: string; reference?: string
  allocations: { saleId: string; amount: Decimal }[]
}

const receiptDates: Record<string, string> = { s39: '2026-11-26', s37: '2026-11-22', s40: '2026-11-28' }
export const clientReceipts: ClientReceipt[] = [
  ...sales.filter((s) => s.status === 'confirmed' && s.receivedAmount.gt(0)).map((s, i) => ({
    id: `rct-${s.id}`, voucherNo: s.id === 's40' ? 'RCT/2026-27/0077' : `RCT/2026-27/007${i + 4}`,
    date: receiptDates[s.id] ?? s.date, clientId: s.clientId, amount: s.receivedAmount,
    mode: 'neft_rtgs' as const, accountId: 'a2', reference: `UTR 7310${2245 + i * 13}`, allocations: [{ saleId: s.id, amount: s.receivedAmount }],
  })),
  // A receipt with no sale to settle: a client advance, balance negative (PRD 14.6)
  { id: 'rct-adv', voucherNo: 'RCT/2026-27/0071', date: '2026-11-21', clientId: 'k4', amount: new Decimal('12000'), mode: 'upi', accountId: 'a2', reference: 'UTR 731001944', allocations: [] },
]

// ------------------------------------------------------------------ client ledger
export type ClientLedgerEntry = { date: string; kind: 'opening' | 'sale' | 'receipt'; ref: string; linkId?: string; change: Decimal }

const KIND_ORDER = { opening: 0, sale: 1, receipt: 2 }

/** + client owes the firm more (sale), - client paid (receipt). */
export function clientLedger(clientId: string): ClientLedgerEntry[] {
  return [
    ...openingPartyBalances.filter((o) => o.kind === 'client' && o.partyId === clientId)
      .map((o) => ({ date: firms[0].goLiveDate, kind: 'opening' as const, ref: o.note, change: new Decimal(o.amount) })),
    ...sales.filter((s) => s.clientId === clientId && s.status === 'confirmed').map((s) => ({ date: s.date, kind: 'sale' as const, ref: s.saleNo!, linkId: s.id, change: s.netReceivable })),
    ...clientReceipts.filter((r) => r.clientId === clientId).map((r) => ({ date: r.date, kind: 'receipt' as const, ref: r.voucherNo, change: r.amount.neg() })),
  ].sort((a, b) => (a.date === b.date ? KIND_ORDER[a.kind] - KIND_ORDER[b.kind] : a.date.localeCompare(b.date)))
}

/** + the client owes the firm, - the client holds an advance (the firm owes the client). */
export const clientBalance = (clientId: string) => clientLedger(clientId).reduce((s, e) => s.plus(e.change), ZERO)
export const clientLastActivity = (clientId: string) => clientLedger(clientId).at(-1)?.date ?? TODAY

export const clientsWithBalance = clients.map((c) => ({ ...c, balance: clientBalance(c.id), lastActivity: clientLastActivity(c.id) }))
export const findClient = (id: string) => clientsWithBalance.find((c) => c.id === id)
